from src.libs.corporate_filters import IdFilter, RecordFilter

from .models import Engagement


class EngagementFilter(RecordFilter):
    company_id = IdFilter()
    service_id = IdFilter()
    assigned_staff_id = IdFilter()

    class Meta:
        model = Engagement
        fields = ("status", "priority")
