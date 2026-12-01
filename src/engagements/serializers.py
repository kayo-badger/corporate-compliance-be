from django.utils import timezone
from rest_framework import serializers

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
    service_name = serializers.CharField(source="service.name", read_only=True)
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
        fields = (
            *AUDIT_FIELDS,
            "company_id",
            "company_name",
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
            for name in ("company", "service"):
                if name in attrs and attrs[name].pk != getattr(self.instance, f"{name}_id"):
                    raise serializers.ValidationError(
                        {
                            f"{name}_id": "Create a new engagement instead of changing this relationship."
                        }
                    )
        else:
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


class EngagementCreateSerializer(EngagementSerializer):
    request_key = serializers.UUIDField(required=False, write_only=True)

    class Meta(EngagementSerializer.Meta):
        fields = (*EngagementSerializer.Meta.fields, "request_key")
