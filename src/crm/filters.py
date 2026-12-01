from django import forms
from django_filters import rest_framework as filters
from rest_framework.exceptions import ValidationError

from src.libs.corporate_filters import IdFilter, RecordFilter

from .models import (
    Client,
    Company,
    CompanyLicence,
    CompanyLocation,
    CompanyNote,
    CompanyStakeholder,
)
from .validators import validate_bs_date


class ClientFilter(RecordFilter):
    district_id = IdFilter()
    relationship_owner_id = IdFilter()

    class Meta:
        model = Client
        fields = ("status",)


class CompanyFilter(RecordFilter):
    category_id = IdFilter()
    owner_id = IdFilter()

    class Meta:
        model = Company
        fields = ("company_type", "company_status")


class CompanyChildFilter(RecordFilter):
    company_id = IdFilter()


class LocationFilter(CompanyChildFilter):
    district_id = IdFilter()

    class Meta:
        model = CompanyLocation
        fields = ("province", "is_primary", "sector")


class BSDateFilter(filters.CharFilter):
    field_class = forms.CharField

    def __init__(self, *args, **kwargs):
        kwargs["validators"] = [validate_bs_date]
        super().__init__(*args, **kwargs)


class LicenceFilter(CompanyChildFilter):
    expiry_from = BSDateFilter(field_name="expiry_date_bs", lookup_expr="gte")
    expiry_to = BSDateFilter(field_name="expiry_date_bs", lookup_expr="lte")

    def filter_queryset(self, queryset):
        data = self.form.cleaned_data
        if (
            data.get("expiry_from")
            and data.get("expiry_to")
            and data["expiry_from"] > data["expiry_to"]
        ):
            raise ValidationError({"expiry_to": "End date cannot precede start date."})
        return super().filter_queryset(queryset)

    class Meta:
        model = CompanyLicence
        fields = ()


class StakeholderFilter(CompanyChildFilter):
    client_id = IdFilter()

    class Meta:
        model = CompanyStakeholder
        fields = ("role",)


class NoteFilter(CompanyChildFilter):
    author_id = IdFilter(field_name="created_by_id")

    class Meta:
        model = CompanyNote
        fields = ()
