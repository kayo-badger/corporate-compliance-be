"""Tenant-local billing, audited unpaid invoice revisions and payment posting."""

import hashlib
import json
from datetime import timedelta
from decimal import ROUND_HALF_UP, Decimal
from uuid import uuid4

from django.db import connection, transaction
from django.db.models import Case, CharField, Count, F, Prefetch, Q, Sum, Value, When
from django.utils import timezone
from rest_framework.exceptions import NotFound, ValidationError

from src.catalog.models import Service
from src.core.models import OrganizationDetails
from src.crm.models import Company
from src.libs.corporate import Conflict

from .models import Bill, BillLine, Payment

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
        Prefetch(
            "items", queryset=BillLine.objects.filter(is_archived=False), to_attr="live_items"
        ),
        Prefetch("payments", queryset=Payment.objects.select_related("created_by")),
    )


def summary(period="total"):
    today = timezone.localdate()
    qs = Bill.objects.filter(void_reason="", is_draft=False, is_archived=False)
    if period != "total":
        start = {
            "today": today,
            "week": today - timedelta(days=today.weekday()),
            "month": today.replace(day=1),
            "year": today.replace(month=1, day=1),
        }[period]
        qs = qs.filter(issue_date__gte=start, issue_date__lte=today)
    remaining = F("total") - F("paid_amount")
    unpaid = Q(paid_amount__lt=F("total"))
    overdue = unpaid & Q(due_date__lt=today)
    # Aggregate bill snapshots without joining lines/payments, which would multiply totals.
    # Collections and balances belong to the same issue-date cohort as billed/discounts.
    return qs.aggregate(
        bill_count=Count("id"),
        billed=Sum("total", default=0),
        collected=Sum("paid_amount", default=0),
        outstanding=Sum(remaining, default=0),
        discounts=Sum(F("standing_discount") + F("extra_discount"), default=0),
        unpaid_count=Count("id", filter=unpaid),
        overdue_count=Count("id", filter=overdue),
        overdue_amount=Sum(remaining, filter=overdue, default=0),
    )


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


def prepare_bill(
    data,
    lock=False,
    linked_service_ids=(),
    legacy_draft=False,
    recorded_discounts=None,
    start_date=None,
):
    if data["extra_discount_value"] and not legacy_draft:
        raise ValidationError(
            {"extra_discount_value": "Apply discounts to individual service lines."}
        )
    issue_date = data.get("issue_date") or timezone.localdate()
    due_date = data.get("due_date")
    if issue_date > timezone.localdate():
        raise ValidationError({"issue_date": "The issue date cannot be in the future."})
    if due_date and due_date < issue_date:
        raise ValidationError({"due_date": "The due date must be on or after the issue date."})
    company = get_company(data["company_id"], lock)
    ids = {item["service_id"] for item in data["items"] if item.get("service_id")}
    available = Q(is_archived=False, status="ACTIVE", currency="NPR")
    if linked_service_ids:
        # An existing engagement can still be priced in NPR after a catalogue change.
        available |= Q(pk__in=linked_service_ids)
    services = (
        Service.objects.filter(available, pk__in=ids).select_related("category").order_by("pk")
    )
    if lock:
        services = services.select_for_update(of=("self",))
    catalog = {service.pk: service for service in services}
    if ids != catalog.keys():
        raise ValidationError({"items": "Select active NPR services in this workspace."})
    if "due_date" not in data and all(item.get("service_id") for item in data["items"]):
        estimates = [
            service.delivery_date(start_date or issue_date) for service in catalog.values()
        ]
        if estimates and None not in estimates:
            latest = max(estimates)
            if latest >= issue_date:
                due_date = latest
    firm = govt = line_discounts = Decimal(0)
    lines = []
    for item in data["items"]:
        service = catalog.get(item.get("service_id"))
        category_name = service.category.name if service and service.category_id else ""
        lines.append(BillLine(**item, category_name=category_name))
        fee = item["quantity"] * (item["firm_fee"] or 0)
        discount = item.get("discount_amount", 0)
        if discount < 0 or discount > fee:
            raise ValidationError({"items": "Service discount exceeds its line subtotal."})
        line_discounts += discount
        firm += fee
        govt += item["quantity"] * (item["govt_fee"] or 0)
    extra = discount_amount(data["extra_discount_type"], data["extra_discount_value"], firm)
    standing = Decimal(0)
    if recorded_discounts is not None:
        standing, extra = recorded_discounts
    if standing + extra + line_discounts > firm:
        raise ValidationError(
            {"extra_discount_value": "Extra discount exceeds the remaining firm fees."}
        )
    extra += line_discounts
    taxable = firm - standing - extra
    tax = data.get("estimated_tax")
    if tax is None:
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
    return company, lines, {"issue_date": issue_date, "due_date": due_date}, amounts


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
        hashes = {fingerprint}
        if "due_date" not in data and existing.due_date is None:
            # Earlier versions normalized an omitted due date to null before hashing.
            previous = json.dumps({**data, "due_date": None}, sort_keys=True, default=str)
            hashes.add(hashlib.sha256(previous.encode()).hexdigest())
        if existing.request_hash not in hashes:
            raise Conflict("This bill request key was already used with different details.")
        return existing.pk, False
    company, lines, dates, amounts = prepare_bill(
        data,
        lock=True,
        linked_service_ids=[row["service_id"] for row in data["items"]] if engagement else (),
        start_date=engagement.start_date if engagement else None,
    )
    if engagement is None and amounts["total"] <= 0:
        raise ValidationError({"items": "A bill must have a positive total."})
    bill = Bill.objects.create(
        **{
            k: v
            for k, v in data.items()
            if k not in {"items", "company_id", "estimated_tax", "issue_date", "due_date"}
        },
        **dates,
        **bill_snapshot(company, amounts),
        uses_estimated_tax="estimated_tax" in data,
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


def bill_snapshot(company, amounts):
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
        standing_discount_type="",
        standing_discount_value=0,
        standing_discount_category="",
    )


def service_discount(name, fee, quantity, row):
    subtotal = (fee or Decimal(0)) * quantity
    value = row.get("discount_value", 0)
    discount = discount_amount(row.get("discount_type", "FIXED"), value, subtotal)
    if (fee is None and value) or discount > subtotal:
        raise ValidationError(
            {"items": f"Discount for {name} requires a known fee and cannot exceed its subtotal."}
        )
    return discount


def price_engagement_lines(rows):
    ids = [row["service"].pk for row in rows]
    services = {
        service.pk: service
        for service in Service.objects.select_for_update()
        .filter(pk__in=ids, is_archived=False, status="ACTIVE")
        .order_by("pk")
    }
    if len(services) != len(rows):
        raise ValidationError({"items": "Choose distinct active services in this workspace."})
    lines = []
    for row in rows:
        service = services[row["service"].pk]
        fee = service.firm_fee if service.currency == "NPR" else None
        if service.fee_type == "PASSTHROUGH_ONLY":
            fee = Decimal(0)
        if "expected_unit_fee" in row and fee != row["expected_unit_fee"]:
            raise Conflict(
                f"The fee for {service.name} changed. Select the service again to review its current price."
            )
        discount = service_discount(service.name, fee, row["quantity"], row)
        lines.append(
            {
                "service_id": service.pk,
                "description": service.name,
                "quantity": row["quantity"],
                "firm_fee": fee,
                "govt_fee": Decimal(0),
                "discount_amount": discount,
            }
        )
    return lines


def bill_new_engagement(engagement, pricing=None):
    if pricing is None:
        service = engagement.service
        firm = engagement.agreed_fee if service.currency == "NPR" else None
        if service.fee_type == "PASSTHROUGH_ONLY" and firm is None:
            firm = Decimal(0)
        items = [
            {
                "service_id": service.pk,
                "description": service.name,
                "quantity": 1,
                "firm_fee": firm,
                "govt_fee": Decimal(0),
            }
        ]
        pricing = {"items": items}
    data = {
        "request_key": uuid4(),
        "company_id": engagement.company_id,
        "issue_date": timezone.localdate(),
        "tax_rate": Decimal(0),
        "extra_discount_type": "FIXED",
        "extra_discount_value": Decimal(0),
        **pricing,
    }
    draft = any(item["firm_fee"] is None for item in data["items"])
    if "estimated_tax" not in pricing:
        draft |= (
            engagement.service.fee_type in {"QUOTE", "HOURLY"}
            or (
                engagement.service.fee_type == "FIXED"
                and engagement.agreed_fee != engagement.service.firm_fee
            )
            or (engagement.service.fee_type == "PASSTHROUGH_ONLY" and items[0]["firm_fee"] != 0)
        )
    issue(data, engagement.created_by, engagement=engagement, draft=draft)


@transaction.atomic
def issue_draft(pk, fees, actor):
    bill = locked_bill(pk)
    if not bill.is_draft:
        raise Conflict("This bill has already been issued.")
    lines = list(bill.current_items)
    if bill.uses_estimated_tax:
        updates = {row["id"]: row for row in fees.get("items", [])}
        if (
            set(updates) != {line.pk for line in lines if line.firm_fee is None}
            or "firm_fee" in fees
        ):
            raise ValidationError({"items": "Enter a unit fee for each unpriced service."})
        for line in lines:
            if line.pk in updates:
                row = updates[line.pk]
                line.firm_fee = row["firm_fee"]
                line.discount_amount = service_discount(
                    line.description, line.firm_fee, line.quantity, row
                )
    else:
        if len(lines) != 1 or "firm_fee" not in fees or "govt_fee" not in fees:
            raise ValidationError({"firm_fee": "Enter both fees for this draft."})
        lines[0].firm_fee, lines[0].govt_fee = fees["firm_fee"], fees["govt_fee"]
    data = {
        "company_id": bill.company_id,
        "issue_date": timezone.localdate(),
        "due_date": fees.get("due_date", bill.due_date),
        "items": [
            {
                "service_id": line.service_id,
                "description": line.description,
                "quantity": line.quantity,
                "firm_fee": line.firm_fee,
                "govt_fee": line.govt_fee,
                "discount_amount": line.discount_amount,
            }
            for line in lines
        ],
        "tax_rate": bill.tax_rate,
        "extra_discount_type": bill.extra_discount_type,
        "extra_discount_value": bill.extra_discount_value,
    }
    if bill.uses_estimated_tax:
        data["estimated_tax"] = bill.tax_amount
    company, _, _, amounts = prepare_bill(
        data,
        lock=True,
        linked_service_ids=[line.service_id for line in lines],
        legacy_draft=not bill.uses_estimated_tax,
    )
    for line in lines:
        line.updated_by = actor
        line.save()
    for field, value in bill_snapshot(company, amounts).items():
        setattr(bill, field, value)
    bill.due_date = data["due_date"]
    bill.issue_date = data["issue_date"]
    bill.is_draft = False
    bill.updated_by = actor
    bill.save()


def revision_items(rows, existing):
    retained_ids = [row["id"] for row in rows if "id" in row]
    if len(retained_ids) != len(set(retained_ids)) or not set(retained_ids) <= existing.keys():
        raise ValidationError({"items": "Use each current line of this bill only once."})
    added_ids = [row["service_id"] for row in rows if "service_id" in row]
    added = Service.objects.filter(
        pk__in=added_ids, is_archived=False, status="ACTIVE", currency="NPR"
    ).in_bulk()
    if set(added_ids) != added.keys():
        raise ValidationError({"items": "Choose an active NPR service in this workspace."})

    items = []
    for row in rows:
        old = existing.get(row.get("id"))
        service_id = old.service_id if old else row["service_id"]
        items.append(
            {
                "service_id": service_id,
                "quantity": row["quantity"],
                "firm_fee": row["firm_fee"],
                "discount_amount": row["discount_amount"],
                "description": old.description if old else added[service_id].name,
                "govt_fee": old.govt_fee if old else Decimal(0),
            }
        )
    retained_services = {existing[i].service_id for i in retained_ids}
    if len(added_ids) != len(set(added_ids)) or retained_services.intersection(added_ids):
        raise ValidationError({"items": "Choose each service once and adjust its quantity."})
    return items, set(retained_ids)


def save_revised_lines(bill, actor, rows, priced, existing, retained_ids):
    for line in existing.values():
        if line.pk not in retained_ids:
            line.is_archived = True
            line.updated_by = actor
            line.save()
    for row, line in zip(rows, priced, strict=True):
        if "id" in row:
            old = existing[row["id"]]
            old.quantity, old.firm_fee, old.discount_amount = (
                line.quantity,
                line.firm_fee,
                line.discount_amount,
            )
            old.updated_by = actor
            old.save()
        else:
            line.bill, line.created_by = bill, actor
            line.save()


@transaction.atomic
def revise_bill(pk, data, actor):
    from src.engagements.models import Engagement

    bill = locked_bill(pk)
    if (
        bill.is_draft
        or bill.void_reason
        or bill.paid_amount
        or not bill.balance
        or bill.payments.exists()
    ):
        raise Conflict(
            "Only issued bills with an outstanding balance and no payments can be edited."
        )
    if bill.updated_at != data["updated_at"]:
        raise Conflict("This bill changed. Reopen it to review the latest amounts.")
    tax_field = "estimated_tax" if bill.uses_estimated_tax else "tax_rate"
    if (data.keys() & {"estimated_tax", "tax_rate"}) != {tax_field}:
        raise ValidationError({tax_field: "Enter the tax for this bill."})

    engagement = (
        Engagement.objects.select_for_update().get(pk=bill.engagement_id)
        if bill.engagement_id
        else None
    )
    existing = {line.pk: line for line in bill.current_items}
    items, retained_ids = revision_items(data["items"], existing)
    # Historical standing and bill-wide awards stay at their issued monetary amounts.
    global_discount = bill.extra_discount - sum(line.discount_amount for line in existing.values())
    _, priced, _, amounts = prepare_bill(
        {
            "company_id": bill.company_id,
            "issue_date": bill.issue_date,
            "due_date": bill.due_date,
            "items": items,
            "extra_discount_type": "FIXED",
            "extra_discount_value": 0,
            "tax_rate": data.get("tax_rate", 0),
            **({"estimated_tax": data[tax_field]} if bill.uses_estimated_tax else {}),
        },
        lock=True,
        linked_service_ids=[existing[i].service_id for i in retained_ids],
        recorded_discounts=(bill.standing_discount, global_discount),
    )
    if engagement:
        engagement.check_open_services([item["service_id"] for item in items])
    elif amounts["total"] <= 0:
        raise ValidationError({"items": "A standalone bill must have a positive total."})

    save_revised_lines(bill, actor, data["items"], priced, existing, retained_ids)
    if engagement:
        primary = bill.current_items.first()
        engagement.service_id, engagement.agreed_fee = primary.service_id, primary.firm_fee
        engagement.currency = "NPR"
        engagement.updated_by = actor
        engagement.save(
            update_fields=["service", "agreed_fee", "currency", "updated_at", "updated_by"]
        )
    for field, value in amounts.items():
        setattr(bill, field, value)
    bill.tax_rate = data.get("tax_rate", bill.tax_rate)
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
