from django import forms
from django_filters import rest_framework as filters
from djangorestframework_camel_case.util import underscoreize
from rest_framework.exceptions import ValidationError


class IdFilter(filters.Filter):
    field_class = forms.IntegerField

    def __init__(self, *args, **kwargs):
        kwargs.setdefault("min_value", 1)
        super().__init__(*args, **kwargs)


class CorporateFilterBackend(filters.DjangoFilterBackend):
    def get_filterset_kwargs(self, request, queryset, view):
        kwargs = super().get_filterset_kwargs(request, queryset, view)
        kwargs["data"] = underscoreize(kwargs["data"], no_underscore_before_number=True)
        return kwargs


class RecordFilter(filters.FilterSet):
    id = IdFilter()
    from_date = filters.DateFilter(field_name="created_at", lookup_expr="date__gte")
    to_date = filters.DateFilter(field_name="created_at", lookup_expr="date__lte")

    def filter_queryset(self, queryset):
        data = self.form.cleaned_data
        if data.get("from_date") and data.get("to_date") and data["from_date"] > data["to_date"]:
            raise ValidationError({"to_date": "End date cannot precede start date."})
        return super().filter_queryset(queryset)
