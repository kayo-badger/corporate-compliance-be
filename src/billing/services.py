"""Issuing a bill freezes prices and identities. Only payments and voids change its balance."""

import hashlib
import json
from decimal import ROUND_HALF_UP, Decimal
from uuid import uuid4

from django.db import connection, transaction
from django.db.models import Case, CharField, Count, F, Prefetch, Q, Sum, Value, When
from django.utils import timezone
from rest_framework.exceptions import NotFound, ValidationError

from src.catalog.models import Service, ServiceCategory
from src.core.models import OrganizationDetails
from src.crm.models import Company
from src.libs.corporate import Conflict

from .models import Bill, BillLine, CompanyDiscount, Payment

CENT = Decimal("0.01")
MAX_AMOUNT = Decimal("999999999999.99")


def bills():
    return Bill.objects.annotate(
        payment_status=Case(
            When(is_draft=True, then=Value("DRAFT")),
            When(~Q(void_reason=""), then=Value("VOID")),
            When(paid_amount=F("total"), then=Value("PAID")),
            When(due_date__lt=timezone.localdate(), then=Value("OVERDUE")),
            When(paid_amount__gt=0, then=Value("PARTIALLY_PAID")),
            default=Value("UNPAID"),
            output_field=CharField(),
        )
    ).prefetch_related(
        "items", Prefetch("payments", queryset=Payment.objects.select_related("created_by"))
    )


def summary():
    remaining = F("total") - F("paid_amount")
    unpaid = Q(paid_amount__lt=F("total"))
    overdue = unpaid & Q(due_date__lt=timezone.localdate())
    result = Bill.objects.filter(void_reason="", is_draft=False).aggregate(
        bill_count=Count("id"),
        billed=Sum("total", default=0),
        collected=Sum("paid_amount", default=0),
        outstanding=Sum(remaining, default=0),
        discounts=Sum(F("standing_discount") + F("extra_discount"), default=0),
        unpaid_count=Count("id", filter=unpaid),
        overdue_count=Count("id", filter=overdue),
        overdue_amount=Sum(remaining, filter=overdue, default=0),
    )
    result["active_discounts"] = CompanyDiscount.objects.filter(is_active=True).count()
    return result


def lock_key(namespace, key):
    # Serialize retried submissions even when the same key is sent for two different parents.
    with connection.cursor() as cursor:
        cursor.execute(
            "SELECT pg_advisory_xact_lock(hashtextextended(%s, 0))",
            [f"{connection.schema_name}/{namespace}/{key}"],
        )


def get_company(pk, lock=False):
    qs = Company.objects.filter(is_archived=False).select_related("owner")
    if lock:
        qs = qs.select_for_update(of=("self",))
    company = qs.filter(pk=pk).first()
    if company is None:
        raise ValidationError({"company_id": "Select a current company in this workspace."})
    return company


def prepare_bill(data, lock=False, linked_service_id=None):
    if data["issue_date"] > timezone.localdate():
        raise ValidationError({"issue_date": "The issue date cannot be in the future."})
    if data["due_date"] and data["due_date"] < data["issue_date"]:
        raise ValidationError({"due_date": "The due date must be on or after the issue date."})
    company = get_company(data["company_id"], lock)
    rule = (
        CompanyDiscount.objects.select_related("category")
        .filter(company=company, is_active=True)
        .first()
    )
    ids = {item["service_id"] for item in data["items"] if item.get("service_id")}
    available = Q(is_archived=False, status="ACTIVE", currency="NPR")
    if linked_service_id is not None:
        # An existing engagement can still be priced in NPR after a catalogue change.
        available |= Q(pk=linked_service_id)
    services = (
        Service.objects.filter(available, pk__in=ids).select_related("category").order_by("pk")
    )
    if lock:
        services = services.select_for_update(of=("self",))
    catalog = {service.pk: service for service in services}
    if ids != catalog.keys():
        raise ValidationError({"items": "Select active NPR services in this workspace."})
    firm = govt = eligible = Decimal(0)
    lines = []
    for item in data["items"]:
        service = catalog.get(item.get("service_id"))
        category_name = service.category.name if service and service.category_id else ""
        lines.append(BillLine(**item, category_name=category_name))
        fee = item["quantity"] * (item["firm_fee"] or 0)
        firm += fee
        govt += item["quantity"] * (item["govt_fee"] or 0)
        if rule and (not rule.category_id or (service and rule.category_id == service.category_id)):
            eligible += fee
    standing = (
        min(eligible, discount_amount(rule.type, rule.value, eligible)) if rule else Decimal(0)
    )
    extra = discount_amount(
        data["extra_discount_type"], data["extra_discount_value"], firm - standing
    )
    if extra > firm - standing:
        raise ValidationError(
            {"extra_discount_value": "Extra discount exceeds the remaining firm fees."}
        )
    taxable = firm - standing - extra
    tax = (taxable * data["tax_rate"] / 100).quantize(CENT, rounding=ROUND_HALF_UP)
    total = taxable + tax + govt
    if max(firm, govt, total) > MAX_AMOUNT:
        raise ValidationError({"items": "Bill exceeds the supported maximum."})
    amounts = {
        "firm_subtotal": firm,
        "govt_subtotal": govt,
        "standing_discount": standing,
        "extra_discount": extra,
        "taxable_amount": taxable,
        "tax_amount": tax,
        "total": total,
    }
    return company, rule, lines, amounts


def discount_amount(kind, value, base):
    if kind == "FIXED":
        return value
    if value > 100:
        raise ValidationError({"extra_discount_value": "Percentage cannot exceed 100."})
    return (base * value / 100).quantize(CENT, rounding=ROUND_HALF_UP)


@transaction.atomic
def issue(data, actor, *, engagement=None, draft=False):
    lock_key("bill", data["request_key"])
    fingerprint = hashlib.sha256(json.dumps(data, sort_keys=True, default=str).encode()).hexdigest()
    existing = Bill.objects.filter(request_key=data["request_key"]).first()
    if existing:
        if existing.request_hash != fingerprint:
            raise Conflict("This bill request key was already used with different details.")
        return existing.pk, False
    company, rule, lines, amounts = prepare_bill(
        data, lock=True, linked_service_id=engagement.service_id if engagement else None
    )
    if engagement is None and amounts["total"] <= 0:
        raise ValidationError({"items": "A bill must have a positive total."})
    bill = Bill.objects.create(
        **{k: v for k, v in data.items() if k not in {"items", "company_id"}},
        **bill_snapshot(company, rule, amounts),
        engagement=engagement,
        is_draft=draft,
        request_hash=fingerprint,
        created_by=actor,
    )
    for line in lines:
        line.bill = bill
        line.created_by = actor
        line.save()
    return bill.pk, True


def bill_snapshot(company, rule, amounts):
    issuer = OrganizationDetails.objects.values(
        "name", "legal_name", "pan", "vat", "address", "phone", "email"
    ).first()
    return dict(
        company=company,
        company_name=company.registered_name,
        client_name=company.owner.full_name,
        pan=company.pan,
        issuer=issuer or {"name": connection.tenant.name},
        **amounts,
        standing_discount_type=rule.type if rule else "",
        standing_discount_value=rule.value if rule else 0,
        standing_discount_category=rule.category.name if rule and rule.category_id else "",
    )


def bill_new_engagement(engagement):
    service = engagement.service
    firm = engagement.agreed_fee
    if service.fee_type == "PASSTHROUGH_ONLY" and firm is None:
        firm = Decimal(0)
    govt = Decimal(0) if service.govt_fee_type == "NONE" else service.govt_fee
    if service.currency != "NPR":
        # Billing is in NPR. Only intrinsically zero charges need no conversion.
        firm = None if firm != 0 else firm
        govt = None if govt != 0 else govt
    data = {
        "request_key": uuid4(),
        "company_id": engagement.company_id,
        "issue_date": timezone.localdate(),
        "due_date": None,
        "items": [
            {
                "service_id": service.pk,
                "description": service.name,
                "quantity": 1,
                "firm_fee": firm,
                "govt_fee": govt,
            }
        ],
        "tax_rate": Decimal(0),
        "extra_discount_type": "FIXED",
        "extra_discount_value": Decimal(0),
    }
    draft = (
        firm is None
        or govt is None
        or service.fee_type in {"QUOTE", "HOURLY"}
        or (service.fee_type == "FIXED" and firm != service.firm_fee)
        or (service.fee_type == "PASSTHROUGH_ONLY" and firm != 0)
    )
    issue(data, engagement.created_by, engagement=engagement, draft=draft)


@transaction.atomic
def issue_draft(pk, fees, actor):
    bill = locked_bill(pk)
    if not bill.is_draft:
        raise Conflict("This bill has already been issued.")
    line = bill.items.get()
    data = {
        "company_id": bill.company_id,
        "issue_date": timezone.localdate(),
        "due_date": None,
        "items": [
            {
                "service_id": line.service_id,
                "description": line.description,
                "quantity": line.quantity,
                **fees,
            }
        ],
        "tax_rate": bill.tax_rate,
        "extra_discount_type": bill.extra_discount_type,
        "extra_discount_value": bill.extra_discount_value,
    }
    company, rule, priced_lines, amounts = prepare_bill(
        data, lock=True, linked_service_id=line.service_id
    )
    line.firm_fee, line.govt_fee = fees["firm_fee"], fees["govt_fee"]
    line.category_name = priced_lines[0].category_name
    line.updated_by = actor
    line.save()
    for field, value in bill_snapshot(company, rule, amounts).items():
        setattr(bill, field, value)
    bill.issue_date = data["issue_date"]
    bill.is_draft = False
    bill.updated_by = actor
    bill.save()


def locked_bill(pk):
    try:
        return Bill.objects.select_for_update().get(pk=pk)
    except Bill.DoesNotExist as exc:
        raise NotFound("Bill not found.") from exc


@transaction.atomic
def record_payment(pk, data, actor):
    lock_key("payment", data["request_key"])
    bill = locked_bill(pk)
    previous = Payment.objects.filter(request_key=data["request_key"]).first()
    if previous:
        if previous.bill_id != bill.pk or any(getattr(previous, k) != v for k, v in data.items()):
            raise Conflict("This payment request key was already used with different details.")
        return
    if bill.is_draft:
        raise Conflict("Issue the draft before recording a payment.")
    if bill.void_reason:
        raise Conflict("Cannot pay a void bill.")
    if not bill.issue_date <= data["paid_on"] <= timezone.localdate():
        raise ValidationError({"paid_on": "Payment date must be between the issue date and today."})
    if data["amount"] > bill.balance:
        raise Conflict("Payment exceeds the outstanding balance.")
    Payment.objects.create(bill=bill, created_by=actor, **data)
    bill.paid_amount += data["amount"]
    bill.updated_by = actor
    bill.save()


@transaction.atomic
def void_bill(pk, reason, actor):
    bill = locked_bill(pk)
    if bill.is_draft:
        raise Conflict("Only issued bills can be voided.")
    if bill.paid_amount:
        raise Conflict("A bill with payments cannot be voided.")
    if not bill.void_reason:
        bill.void_reason = reason
        bill.updated_by = actor
        bill.save()


@transaction.atomic
def save_discount(data, actor):
    company = get_company(data["company_id"], lock=True)
    rule = CompanyDiscount.objects.filter(company=company).first()
    if rule is None:
        rule = CompanyDiscount(company=company, created_by=actor)
    else:
        rule.updated_by = actor
    category_id = data["category_id"]
    if (
        category_id
        and category_id != rule.category_id
        and not ServiceCategory.objects.select_for_update()
        .filter(pk=category_id, is_archived=False)
        .exists()
    ):
        raise ValidationError({"category_id": "Select a current category in this workspace."})
    rule.category_id = category_id
    rule.type = data["type"]
    rule.value = data["value"]
    rule.is_active = data["active"]
    rule.notes = data["notes"]
    rule.save()
    return rule
