from rest_framework import serializers

from src.libs.corporate import AUDIT_FIELDS, CorporateSerializer

from .models import OrganizationDetails


class OrganizationDetailsSerializer(CorporateSerializer):
    class Meta:
        model = OrganizationDetails
        fields = (
            *AUDIT_FIELDS,
            "name",
            "legal_name",
            "tagline",
            "registration_number",
            "pan",
            "vat",
            "email",
            "phone",
            "website_url",
            "address",
            "logo_url",
        )
        read_only_fields = AUDIT_FIELDS


class EngagementCountsSerializer(serializers.Serializer):
    pending = serializers.IntegerField()
    in_progress = serializers.IntegerField()
    completed = serializers.IntegerField()
    cancelled = serializers.IntegerField()


class DashboardSummarySerializer(serializers.Serializer):
    total_clients = serializers.IntegerField(required=False)
    total_companies = serializers.IntegerField(required=False)
    active_services = serializers.IntegerField(required=False)
    total_services = serializers.IntegerField(required=False)
    total_users = serializers.IntegerField(required=False)
    total_enquiries = serializers.IntegerField(required=False)
    total_interactions = serializers.IntegerField(required=False)
    total_engagements = serializers.IntegerField(required=False)
    total_engagements_section = EngagementCountsSerializer(required=False)
