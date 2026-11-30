from rest_framework import serializers

from src.catalog.models import Service
from src.crm.models import Client
from src.libs.corporate import AUDIT_FIELDS, CorporateSerializer, LiveRelatedField
from src.user.models import User

from .models import Enquiry, Interaction


class EnquirySerializer(CorporateSerializer):
    service_id = LiveRelatedField(source="service", queryset=Service.objects.all())
    service_name = serializers.CharField(source="service.name", read_only=True)
    assigned_staff_id = LiveRelatedField(
        source="assigned_staff", queryset=User.objects.all(), required=False, allow_null=True
    )
    assigned_staff_name = serializers.CharField(
        source="assigned_staff.full_name", default=None, read_only=True
    )

    class Meta:
        model = Enquiry
        fields = (
            *AUDIT_FIELDS,
            "contact_name",
            "contact_email",
            "contact_phone",
            "contact_address",
            "service_id",
            "service_name",
            "assigned_staff_id",
            "assigned_staff_name",
            "description",
            "status",
        )
        read_only_fields = AUDIT_FIELDS


class InteractionSerializer(CorporateSerializer):
    client_id = LiveRelatedField(source="client", queryset=Client.objects.all())
    client_name = serializers.CharField(source="client.full_name", read_only=True)

    class Meta:
        model = Interaction
        fields = (
            *AUDIT_FIELDS,
            "client_id",
            "client_name",
            "channel",
            "subject",
            "about",
            "description",
            "follow_up_date",
        )
        read_only_fields = AUDIT_FIELDS
