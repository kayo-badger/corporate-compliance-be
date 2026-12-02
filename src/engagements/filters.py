from django.db.models import Exists, OuterRef, Q

from src.billing.models import BillLine
from src.libs.corporate_filters import IdFilter, RecordFilter

from .models import Engagement


class EngagementFilter(RecordFilter):
    company_id = IdFilter()
    service_id = IdFilter(method="filter_service")
    assigned_staff_id = IdFilter()

    def filter_service(self, queryset, name, value):
        lines = BillLine.objects.filter(
            bill__engagement_id=OuterRef("pk"), service_id=value, is_archived=False
        )
        return queryset.filter(Q(service_id=value) | Exists(lines))

    class Meta:
        model = Engagement
        fields = ("status", "priority")
