from decimal import Decimal
from typing import Any

from django.core.exceptions import ValidationError
from django.core.validators import MinValueValidator
from django.db import models
from django.db.models import F, Q

from src.base.corporate import CorporateRecord, choices

DISCOUNT_TYPES = choices("PERCENTAGE", "FIXED")
PAYMENT_METHODS = choices("CASH", "BANK_TRANSFER", "CHEQUE", "DIGITAL_WALLET", "OTHER")
STATUSES = ("DRAFT", "UNPAID", "PARTIALLY_PAID", "PAID", "OVERDUE", "VOID")


def amount(**kwargs) -> "models.DecimalField[Any, Decimal]":
    return models.DecimalField(
        max_digits=14, decimal_places=2, validators=[MinValueValidator(0)], **kwargs
    )


class Bill(CorporateRecord):
    uses_estimated_tax = models.BooleanField(default=False)
    is_draft = models.BooleanField(default=False)
    engagement = models.OneToOneField(
        "engagements.Engagement",
        on_delete=models.PROTECT,
        null=True,
        blank=True,
        related_name="bill",
        editable=False,
    )
    request_key = models.UUIDField(unique=True)
    request_hash = models.CharField(max_length=64)
    company = models.ForeignKey("crm.Company", on_delete=models.PROTECT)
    company_name = models.CharField(max_length=255)
    client_name = models.CharField(max_length=200)
    pan = models.CharField(max_length=30, blank=True)
    issuer = models.JSONField()
    issue_date = models.DateField(db_index=True)
    due_date = models.DateField(null=True, blank=True, db_index=True)
    notes = models.TextField(blank=True)
    void_reason = models.CharField(max_length=500, blank=True)
    standing_discount_type = models.CharField(max_length=10, choices=DISCOUNT_TYPES, blank=True)
    standing_discount_value = amount(default=0)
    standing_discount_category = models.CharField(max_length=255, blank=True)
    extra_discount_type = models.CharField(max_length=10, choices=DISCOUNT_TYPES)
    extra_discount_value = amount()
    tax_rate = amount()
    firm_subtotal = amount()
    govt_subtotal = amount()
    standing_discount = amount()
    extra_discount = amount()
    taxable_amount = amount()
    tax_amount = amount()
    total = amount()
    paid_amount = amount(default=Decimal("0.00"))

    @property
    def current_items(self):
        if hasattr(self, "live_items"):
            return self.live_items
        return self.items.filter(is_archived=False)

    @property
    def bill_number(self) -> str:
        return f"BILL-{self.issue_date.year}-{self.pk:06d}"

    @property
    def balance(self) -> Decimal:
        return Decimal(0) if self.is_draft or self.void_reason else self.total - self.paid_amount

    class Meta(CorporateRecord.Meta):
        constraints = (
            models.CheckConstraint(
                condition=(
                    (Q(total__gt=0) | Q(engagement__isnull=False, total=0))
                    & Q(paid_amount__gte=0, paid_amount__lte=F("total"))
                    & (
                        ~Q(is_draft=True)
                        | Q(engagement__isnull=False, paid_amount=0, void_reason="")
                    )
                ),
                name="billing_valid_balance",
            ),
            models.CheckConstraint(
                condition=Q(void_reason="") | Q(paid_amount=0), name="billing_unpaid_void"
            ),
            models.CheckConstraint(
                condition=Q(due_date__isnull=True) | Q(due_date__gte=F("issue_date")),
                name="billing_due_after_issue",
            ),
            models.CheckConstraint(condition=Q(tax_rate__range=(0, 100)), name="billing_tax_range"),
        )


class BillLine(CorporateRecord):
    bill = models.ForeignKey(Bill, on_delete=models.PROTECT, related_name="items")
    service = models.ForeignKey("catalog.Service", on_delete=models.PROTECT, null=True, blank=True)
    description = models.CharField(max_length=250)
    discount_amount = amount(default=0)
    category_name = models.CharField(max_length=255, blank=True)
    quantity = models.PositiveIntegerField()
    firm_fee = amount(null=True, blank=True)
    govt_fee = amount(null=True, blank=True)

    @property
    def total(self) -> Decimal | None:
        if self.firm_fee is None or self.govt_fee is None:
            return None
        return self.quantity * (self.firm_fee + self.govt_fee) - self.discount_amount

    def clean(self):
        super().clean()
        if (
            self.bill_id
            and (self.firm_fee is None or self.govt_fee is None)
            and not self.bill.is_draft
        ):
            raise ValidationError("An issued bill requires both fees.")

    class Meta(CorporateRecord.Meta):
        ordering = ("id",)
        constraints = (
            models.CheckConstraint(
                condition=Q(discount_amount__gte=0)
                & (
                    Q(firm_fee__isnull=True, discount_amount=0)
                    | Q(discount_amount__lte=F("quantity") * F("firm_fee"), firm_fee__isnull=False)
                ),
                name="billing_line_discount_within_fee",
            ),
            models.CheckConstraint(
                condition=Q(quantity__range=(1, 10000), firm_fee__gte=0, govt_fee__gte=0),
                name="billing_line_valid",
            ),
        )


class Payment(CorporateRecord):
    bill = models.ForeignKey(Bill, on_delete=models.PROTECT, related_name="payments")
    request_key = models.UUIDField(unique=True)
    amount = amount()
    paid_on = models.DateField()
    method = models.CharField(max_length=20, choices=PAYMENT_METHODS)
    reference = models.CharField(max_length=150, blank=True)
    notes = models.CharField(max_length=1000, blank=True)

    class Meta(CorporateRecord.Meta):
        ordering = ("paid_on", "id")
        constraints = (
            models.CheckConstraint(condition=Q(amount__gt=0), name="billing_positive_payment"),
        )
