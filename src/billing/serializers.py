from datetime import date
from decimal import Decimal

from rest_framework import serializers as s

from .models import DISCOUNT_TYPES, PAYMENT_METHODS, Bill, BillLine, Payment


def money_field(**kwargs):
    return s.DecimalField(
        max_digits=kwargs.pop("max_digits", 14), decimal_places=2, coerce_to_string=False, **kwargs
    )


class BillingInput(s.Serializer):
    def to_internal_value(self, data):
        if isinstance(data, dict) and (extra := data.keys() - self.fields.keys()):
            raise s.ValidationError(dict.fromkeys(extra, "Unknown or read-only field."))
        return super().to_internal_value(data)


class LineInput(BillingInput):
    discount_amount = money_field(min_value=0, required=False)
    service_id = s.IntegerField(default=None, allow_null=True, min_value=1)
    description = s.CharField(max_length=250)
    quantity = s.IntegerField(min_value=1, max_value=10000)
    firm_fee = money_field(min_value=0)
    govt_fee = money_field(min_value=0)


class BillInput(BillingInput):
    request_key = s.UUIDField()
    company_id = s.IntegerField(min_value=1)
    issue_date = s.DateField(required=False)
    due_date = s.DateField(required=False, allow_null=True)
    items = LineInput(many=True, allow_empty=False, max_length=50)
    extra_discount_type = s.ChoiceField(choices=DISCOUNT_TYPES, default="FIXED")
    extra_discount_value = money_field(min_value=0, default=Decimal("0.00"))
    tax_rate = money_field(min_value=0, max_value=100, default=Decimal("0.00"))
    notes = s.CharField(max_length=2000, default="", allow_blank=True)


class RevisedLineInput(BillingInput):
    id = s.IntegerField(min_value=1, required=False)
    service_id = s.IntegerField(min_value=1, required=False)
    quantity = s.IntegerField(min_value=1, max_value=10000)
    firm_fee = money_field(min_value=0)
    discount_amount = money_field(min_value=0)

    def validate(self, attrs):
        if ("id" in attrs) == ("service_id" in attrs):
            raise s.ValidationError(
                "Provide an existing bill line ID or a new catalogue service ID."
            )
        return attrs


class BillRevisionInput(BillingInput):
    updated_at = s.DateTimeField()
    items = RevisedLineInput(many=True, allow_empty=False, max_length=50)
    estimated_tax = money_field(min_value=0, required=False)
    tax_rate = money_field(min_value=0, max_value=100, required=False)


class PaymentInput(BillingInput):
    request_key = s.UUIDField()
    amount = money_field(min_value=Decimal("0.01"))
    paid_on = s.DateField()
    method = s.ChoiceField(choices=PAYMENT_METHODS)
    reference = s.CharField(max_length=150, default="", allow_blank=True)
    notes = s.CharField(max_length=1000, default="", allow_blank=True)


class DraftLineFee(BillingInput):
    discount_type = s.ChoiceField(choices=DISCOUNT_TYPES, default="FIXED")
    discount_value = money_field(min_value=0, default=0)
    id = s.IntegerField(min_value=1)
    firm_fee = money_field(min_value=0)


class DraftIssueInput(BillingInput):
    items = DraftLineFee(many=True, required=False, max_length=50)
    due_date = s.DateField(required=False, allow_null=True)
    firm_fee = money_field(min_value=0, required=False)
    govt_fee = money_field(min_value=0, required=False)

    def validate(self, attrs):
        if "items" in attrs:
            ids = [line["id"] for line in attrs["items"]]
            if len(ids) != len(set(ids)) or {"firm_fee", "govt_fee"} & attrs.keys():
                raise s.ValidationError({"items": "Provide each line once."})
        return attrs


class VoidInput(BillingInput):
    reason = s.CharField(max_length=500)


class Amounts(s.Serializer):
    firm_subtotal = money_field()
    govt_subtotal = money_field()
    standing_discount = money_field()
    extra_discount = money_field()
    taxable_amount = money_field()
    tax_amount = money_field()
    total = money_field()


class LineOutput(s.ModelSerializer):
    discount_amount = money_field(read_only=True)
    total = money_field(read_only=True, max_digits=15, allow_null=True)
    firm_fee = money_field(allow_null=True)
    govt_fee = money_field(allow_null=True)

    class Meta:
        model = BillLine
        fields = (
            "id",
            "service_id",
            "description",
            "quantity",
            "firm_fee",
            "govt_fee",
            "category_name",
            "discount_amount",
            "total",
        )


class PaymentOutput(s.ModelSerializer):
    amount = money_field()
    recorded_by = s.CharField(source="created_by.username")
    recorded_at = s.DateTimeField(source="created_at")

    class Meta:
        model = Payment
        fields = (
            "id",
            "amount",
            "paid_on",
            "method",
            "reference",
            "notes",
            "recorded_at",
            "recorded_by",
        )


class IssuerOutput(s.Serializer):
    name = s.CharField()
    legal_name = s.CharField(required=False)
    address = s.CharField(required=False)
    email = s.CharField(required=False)
    phone = s.CharField(required=False)
    pan = s.CharField(required=False)
    vat = s.CharField(required=False)


class BillOutput(s.ModelSerializer):
    issue_date = s.SerializerMethodField()
    issuer = IssuerOutput()
    items = LineOutput(source="current_items", many=True)
    payments = PaymentOutput(many=True)
    amounts = Amounts(source="*")
    status = s.CharField(source="payment_status")
    bill_number = s.CharField()
    currency = s.CharField(default="NPR")
    balance = money_field()
    paid_amount = money_field()
    tax_rate = money_field()
    standing_discount_value = money_field()
    extra_discount_value = money_field()

    def get_issue_date(self, bill: Bill) -> date | None:
        return None if bill.is_draft else bill.issue_date

    class Meta:
        model = Bill
        fields = (
            "id",
            "bill_number",
            "updated_at",
            "engagement_id",
            "company_id",
            "company_name",
            "client_name",
            "pan",
            "issuer",
            "currency",
            "issue_date",
            "due_date",
            "items",
            "payments",
            "amounts",
            "status",
            "balance",
            "paid_amount",
            "tax_rate",
            "uses_estimated_tax",
            "standing_discount_type",
            "standing_discount_value",
            "standing_discount_category",
            "extra_discount_type",
            "extra_discount_value",
            "notes",
            "void_reason",
        )


class SummaryOutput(s.Serializer):
    bill_count = s.IntegerField()
    billed = money_field(max_digits=28)
    collected = money_field(max_digits=28)
    outstanding = money_field(max_digits=28)
    discounts = money_field(max_digits=28)
    unpaid_count = s.IntegerField()
    overdue_count = s.IntegerField()
    overdue_amount = money_field(max_digits=28)


class CompanyOption(s.Serializer):
    id = s.IntegerField()
    name = s.CharField(source="registered_name")
    client_name = s.CharField(source="owner.full_name")
    pan = s.CharField()
