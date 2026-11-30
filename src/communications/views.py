from src.libs.corporate import CorporateViewSet

from .filters import EnquiryFilter, InteractionFilter
from .models import Enquiry, Interaction
from .serializers import EnquirySerializer, InteractionSerializer


class EnquiryViewSet(CorporateViewSet):
    queryset = Enquiry.objects.select_related("service", "assigned_staff")
    serializer_class = EnquirySerializer
    permission_resource = "enquiry_log"
    filterset_class = EnquiryFilter
    search_fields = (
        "contact_name",
        "contact_email",
        "contact_phone",
        "description",
        "service__name",
    )
    ordering_fields = ("id", "created_at", "updated_at", "status")


class InteractionViewSet(CorporateViewSet):
    queryset = Interaction.objects.select_related("client")
    serializer_class = InteractionSerializer
    permission_resource = "log_interaction"
    filterset_class = InteractionFilter
    search_fields = ("subject", "description", "about", "client__full_name")
    ordering_fields = ("id", "created_at", "follow_up_date", "channel")
