from django_filters import rest_framework as filters
from rest_framework.exceptions import ValidationError

from src.libs.corporate_filters import IdFilter, RecordFilter

from .models import Enquiry, Interaction


class EnquiryFilter(RecordFilter):
    service_id = IdFilter()
    assigned_staff_id = IdFilter()

    class Meta:
        model = Enquiry
        fields = ("status",)


class InteractionFilter(RecordFilter):
    client_id = IdFilter()
    follow_up_from = filters.DateFilter(field_name="follow_up_date", lookup_expr="gte")
    follow_up_to = filters.DateFilter(field_name="follow_up_date", lookup_expr="lte")

    def filter_queryset(self, queryset):
        data = self.form.cleaned_data
        if (
            data.get("follow_up_from")
            and data.get("follow_up_to")
            and data["follow_up_from"] > data["follow_up_to"]
        ):
            raise ValidationError({"follow_up_to": "End date cannot precede start date."})
        return super().filter_queryset(queryset)

    class Meta:
        model = Interaction
        fields = ("channel", "follow_up_date")
