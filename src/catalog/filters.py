from src.libs.corporate_filters import IdFilter, RecordFilter

from .models import Service, ServiceCategory


class CategoryFilter(RecordFilter):
    class Meta:
        model = ServiceCategory
        fields = ()


class ServiceFilter(RecordFilter):
    category_id = IdFilter()

    class Meta:
        model = Service
        fields = ("status", "fee_type", "billing_frequency", "government_body")
