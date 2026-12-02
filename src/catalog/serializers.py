from rest_framework import serializers

from src.libs.corporate import AUDIT_FIELDS, CorporateSerializer, LiveRelatedField

from .models import Service, ServiceCategory


class CategoryBriefSerializer(serializers.ModelSerializer):
    class Meta:
        model = ServiceCategory
        fields = ("id", "name")


class ServiceCategorySerializer(CorporateSerializer):
    class Meta:
        model = ServiceCategory
        fields = (*AUDIT_FIELDS, "name", "description")
        read_only_fields = AUDIT_FIELDS


class ServiceSerializer(CorporateSerializer):
    # Newly created services have no dependencies. Existing rows are annotated by the view.
    can_delete = serializers.BooleanField(read_only=True, default=True)
    category_id = LiveRelatedField(
        source="category", queryset=ServiceCategory.objects.all(), required=False, allow_null=True
    )
    category = CategoryBriefSerializer(read_only=True, allow_null=True)

    class Meta:
        model = Service
        fields = (
            *AUDIT_FIELDS,
            "name",
            "category_id",
            "category",
            "description",
            "status",
            "can_delete",
            "fee_type",
            "firm_fee",
            "currency",
            "govt_fee_type",
            "govt_fee",
            "govt_fee_note",
            "billing_frequency",
            "typical_duration_min",
            "typical_duration_max",
            "typical_duration_unit",
            "government_body",
            "sort_order",
        )
        read_only_fields = AUDIT_FIELDS

    def validate(self, attrs):
        # Changing from a fixed fee clears the old amount, but an explicitly
        # supplied amount must still satisfy the effective model state.
        for kind, amount in (("fee_type", "firm_fee"), ("govt_fee_type", "govt_fee")):
            if kind in attrs and attrs[kind] != "FIXED" and amount not in attrs:
                attrs[amount] = None
        return super().validate(attrs)


class ServiceReorderSerializer(serializers.Serializer):
    ordered_ids = serializers.ListField(
        child=serializers.IntegerField(min_value=1), allow_empty=False, max_length=1000
    )

    def validate_ordered_ids(self, value):
        if len(set(value)) != len(value):
            raise serializers.ValidationError("Each service must appear once.")
        return value
