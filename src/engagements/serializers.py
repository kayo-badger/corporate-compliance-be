from django.utils import timezone
from rest_framework import serializers

from src.billing.serializers import BillingInput, LineOutput, money_field
from src.catalog.models import Service
from src.crm.models import Company
from src.libs.corporate import AUDIT_FIELDS, CorporateSerializer, LiveRelatedField
from src.user.models import User

from .models import Engagement


class EngagementReorderSerializer(serializers.Serializer):
    status = serializers.ChoiceField(choices=Engagement._meta.get_field("status").choices)
    anchor_id = serializers.IntegerField(min_value=1)
    placement = serializers.ChoiceField(choices=("before", "after"))


class EngagementSerializer(CorporateSerializer):
    def create(self, validated_data):
        engagement = Engagement(**validated_data)
        engagement.save(use_catalogue_fee="agreed_fee" not in self.initial_data)
        return engagement

    company_id = LiveRelatedField(source="company", queryset=Company.objects.all())
    company_name = serializers.CharField(source="company.registered_name", read_only=True)
    service_id = LiveRelatedField(source="service", queryset=Service.objects.all())
    service_name = serializers.SerializerMethodField()
    bill_id = serializers.IntegerField(source="bill.pk", read_only=True, allow_null=True)
    service_lines = LineOutput(source="bill.current_items", many=True, read_only=True, default=list)
    due_date = serializers.DateField(source="bill.due_date", read_only=True, default=None)
    extra_notes = serializers.CharField(source="bill.notes", read_only=True, default="")
    estimated_tax = money_field(source="bill.tax_amount", read_only=True, default=None)

    def get_service_name(self, engagement: Engagement) -> str:
        bill = getattr(engagement, "bill", None)
        if bill:
            return ", ".join(line.description for line in bill.current_items)
        return engagement.service.name

    catalogue_firm_fee = serializers.DecimalField(
        source="service.firm_fee", max_digits=14, decimal_places=2, read_only=True
    )
    assigned_staff_id = LiveRelatedField(
        source="assigned_staff", queryset=User.objects.all(), required=False, allow_null=True
    )
    assigned_staff_name = serializers.SerializerMethodField()

    def get_assigned_staff_name(self, engagement: Engagement) -> str | None:
        staff = engagement.assigned_staff
        if staff is None:
            return None
        return staff.compose_full_name().strip() or staff.full_name.strip() or staff.username

    class Meta:
        model = Engagement
        fields: tuple[str, ...] = (
            *AUDIT_FIELDS,
            "company_id",
            "company_name",
            "bill_id",
            "service_lines",
            "due_date",
            "estimated_tax",
            "extra_notes",
            "service_id",
            "service_name",
            "catalogue_firm_fee",
            "assigned_staff_id",
            "assigned_staff_name",
            "agreed_fee",
            "currency",
            "status",
            "priority",
            "start_date",
            "completed_at",
        )
        read_only_fields = (*AUDIT_FIELDS, "currency")
        validators = ()

    def validate(self, attrs):
        if self.instance:
            if "agreed_fee" in attrs and getattr(
                getattr(self.instance, "bill", None), "uses_estimated_tax", False
            ):
                raise serializers.ValidationError(
                    {"agreed_fee": "Service prices are recorded on the bill."}
                )
            for name in ("company", "service"):
                if name in attrs and attrs[name].pk != getattr(self.instance, f"{name}_id"):
                    raise serializers.ValidationError(
                        {
                            f"{name}_id": "Create a new engagement instead of changing this relationship."
                        }
                    )
        else:
            attrs["start_date"] = attrs.get("start_date") or timezone.localdate()
            service = attrs.get("service")
            if service:
                attrs.setdefault("agreed_fee", service.firm_fee)
                attrs["currency"] = service.currency
        state = attrs.get("status", self.instance.status if self.instance else "PENDING")
        if state == "COMPLETED":
            attrs.setdefault(
                "completed_at",
                self.instance.completed_at
                if self.instance and self.instance.completed_at
                else timezone.now(),
            )
        elif "completed_at" not in attrs:
            attrs["completed_at"] = None
        return super().validate(attrs)


class EngagementLineInput(BillingInput):
    expected_unit_fee = money_field(min_value=0, allow_null=True, required=False)
    service_id = LiveRelatedField(source="service", queryset=Service.objects.all())
    quantity = serializers.IntegerField(min_value=1, max_value=10000, default=1)
    discount_type = serializers.ChoiceField(choices=["PERCENTAGE", "FIXED"], default="FIXED")
    discount_value = money_field(min_value=0, default=0)


class EngagementCreateSerializer(EngagementSerializer):
    request_key = serializers.UUIDField(required=False, write_only=True)
    service_id = LiveRelatedField(source="service", queryset=Service.objects.all(), required=False)
    items = EngagementLineInput(
        many=True, allow_empty=False, max_length=50, required=False, write_only=True
    )
    estimated_tax = money_field(min_value=0, required=False, write_only=True)
    due_date = serializers.DateField(required=False, allow_null=True, write_only=True)
    extra_notes = serializers.CharField(
        max_length=2000, required=False, allow_blank=True, write_only=True
    )

    class Meta(EngagementSerializer.Meta):
        fields = (*EngagementSerializer.Meta.fields, "request_key", "items")

    def validate(self, attrs):
        rows = attrs.get("items")
        if rows:
            if "service" in attrs or "agreed_fee" in attrs:
                raise serializers.ValidationError(
                    {"items": "Select services and fees through the line items."}
                )
            if len({row["service"].pk for row in rows}) != len(rows):
                raise serializers.ValidationError(
                    {"items": "Choose each service once and set its quantity."}
                )
            attrs["service"] = rows[0]["service"]
        elif "service" not in attrs or {"estimated_tax", "due_date", "extra_notes"} & attrs.keys():
            raise serializers.ValidationError({"items": "Select at least one service."})
        if attrs.get("due_date") and attrs["due_date"] < timezone.localdate():
            raise serializers.ValidationError({"due_date": "Choose today or a later due date."})
        return super().validate(attrs)

    def create(self, validated_data):
        rows = validated_data.pop("items", None)
        if rows is None:
            return super().create(validated_data)
        pricing = {
            "items": rows,
            **(
                {"due_date": validated_data.pop("due_date")} if "due_date" in validated_data else {}
            ),
            "estimated_tax": validated_data.pop("estimated_tax", 0),
            "notes": validated_data.pop("extra_notes", ""),
        }
        engagement = Engagement(**validated_data)
        engagement.save(pricing=pricing, use_catalogue_fee=True)
        return engagement
