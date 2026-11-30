from src.libs.corporate import CorporateViewSet, lock_references

from .filters import EngagementFilter
from .models import Engagement
from .serializers import EngagementSerializer


class EngagementViewSet(CorporateViewSet):
    queryset = Engagement.objects.select_related("company", "service", "assigned_staff")
    serializer_class = EngagementSerializer
    permission_resource = "company_service"
    filterset_class = EngagementFilter
    search_fields = ("company__registered_name", "service__name", "assigned_staff__full_name")
    ordering_fields = ("id", "created_at", "start_date", "completed_at", "priority")

    def perform_create(self, serializer):
        values = serializer.validated_data
        lock_references(values)
        service = values["service"]
        # Capture the locked catalogue row, including a fee edited while the
        # request was being validated. Explicit null remains an unquoted fee.
        if "agreed_fee" not in serializer.initial_data:
            values["agreed_fee"] = service.firm_fee
        values["currency"] = service.currency
        serializer.save(created_by=self.request.user)

    def perform_update(self, serializer):
        values = dict(serializer.validated_data)
        state = values.get("status", serializer.instance.status)
        if state in {"PENDING", "IN_PROGRESS"}:
            # Serialize reopening with company archival, even when PATCH omits
            # companyId. Service catalogue archival preserves existing work.
            values.setdefault("company", serializer.instance.company)
        lock_references(values)
        serializer.validated_data.update(values)
        serializer.save(updated_by=self.request.user)
