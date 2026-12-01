from django.db import IntegrityError, transaction
from django.db.models import Prefetch
from rest_framework import serializers
from rest_framework.decorators import action
from rest_framework.generics import ListAPIView

from src.libs.corporate import Conflict, CorporatePermission, CorporateViewSet

from .filters import (
    ClientFilter,
    CompanyFilter,
    LicenceFilter,
    LocationFilter,
    NoteFilter,
    StakeholderFilter,
)
from .models import (
    Client,
    Company,
    CompanyCategory,
    CompanyLicence,
    CompanyLocation,
    CompanyNote,
    CompanyStakeholder,
    District,
)
from .serializers import (
    ClientSerializer,
    CompanyCategorySerializer,
    CompanyLicenceSerializer,
    CompanyListSerializer,
    CompanyLocationSerializer,
    CompanyNoteSerializer,
    CompanyProfileSerializer,
    CompanySerializer,
    CompanyStakeholderSerializer,
    DistrictSerializer,
)


class DistrictListView(ListAPIView):
    queryset = District.objects.all()
    serializer_class = DistrictSerializer
    permission_classes = (CorporatePermission,)
    permission_resource = "district"
    pagination_class = None
    filter_backends = ()


class ClientViewSet(CorporateViewSet):
    queryset = Client.with_delete_eligibility().select_related("district", "relationship_owner")
    serializer_class = ClientSerializer
    permission_resource = "client"
    filterset_class = ClientFilter
    search_fields = ("full_name", "phone", "email", "citizenship_no", "address")
    ordering_fields = ("id", "full_name", "created_at", "updated_at", "status")

    def check_archive(self, instance):
        reason = instance.archive_block_reason()
        if reason:
            raise Conflict(reason)


class CompanyCategoryViewSet(CorporateViewSet):
    queryset = CompanyCategory.with_delete_eligibility()
    serializer_class = CompanyCategorySerializer
    permission_resource = "company_category"
    search_fields = ("name",)
    ordering_fields = ("id", "name")
    ordering = ("name", "id")

    def check_archive(self, instance):
        if instance.archive_block_reason():
            raise Conflict("This category is assigned to a company and cannot be deleted.")


class CompanyViewSet(CorporateViewSet):
    queryset = Company.with_delete_eligibility().select_related("owner", "category")
    serializer_class = CompanySerializer
    permission_resource = "company"
    filterset_class = CompanyFilter
    search_fields = ("registered_name", "registration_no", "pan", "vat", "owner__full_name")
    ordering_fields = ("id", "registered_name", "created_at", "updated_at")

    def handle_exception(self, exc):
        if isinstance(exc, IntegrityError):
            diagnostic = getattr(exc.__cause__, "diag", None)
            field = {"crm_company_pan_taken": "pan", "crm_company_vat_taken": "vat"}.get(
                getattr(diagnostic, "constraint_name", None)
            )
            if field:
                exc = serializers.ValidationError({field: [Company.tax_number_conflict]})
        return super().handle_exception(exc)

    def get_serializer_class(self):
        if self.action == "list":
            return CompanyListSerializer
        if self.action == "profile" and self.request.method == "GET":
            return CompanyProfileSerializer
        return CompanySerializer

    def get_queryset(self):
        queryset = super().get_queryset()
        if self.action == "profile" and self.request.method == "GET":
            queryset = queryset.prefetch_related(
                Prefetch(
                    "locations",
                    queryset=CompanyLocation.objects.filter(is_archived=False).select_related(
                        "district"
                    ),
                    to_attr="live_locations",
                ),
                Prefetch(
                    "licences",
                    queryset=CompanyLicence.objects.filter(is_archived=False),
                    to_attr="live_licences",
                ),
                Prefetch(
                    "stakeholders",
                    queryset=CompanyStakeholder.objects.filter(is_archived=False).select_related(
                        "client"
                    ),
                    to_attr="live_stakeholders",
                ),
                Prefetch(
                    "notes",
                    queryset=CompanyNote.objects.filter(is_archived=False).select_related(
                        "created_by"
                    ),
                    to_attr="live_notes",
                ),
            )
        return queryset

    def check_archive(self, instance):
        reason = instance.archive_block_reason()
        if reason:
            raise Conflict(reason)

    @action(detail=True, methods=["get", "patch"])
    @transaction.atomic
    def profile(self, request, *args, **kwargs):
        if request.method == "PATCH":
            return self.partial_update(request, *args, **kwargs)
        return self.retrieve(request, *args, **kwargs)


class CompanyLocationViewSet(CorporateViewSet):
    queryset = CompanyLocation.objects.select_related("company", "district")
    serializer_class = CompanyLocationSerializer
    permission_resource = "company_location"
    filterset_class = LocationFilter
    search_fields = ("municipality_ward", "sector", "company__registered_name")
    ordering_fields = ("id", "created_at", "updated_at", "is_primary")

    @transaction.atomic
    def update(self, request, *args, **kwargs):
        company_id = (
            CompanyLocation.objects.filter(pk=kwargs.get("pk"), is_archived=False)
            .values_list("company_id", flat=True)
            .first()
        )
        if company_id:
            Company.objects.select_for_update().get(pk=company_id)
        return super().update(request, *args, **kwargs)

    def _prepare_primary(self, serializer):
        instance = serializer.instance
        company = serializer.validated_data.get("company", instance.company if instance else None)
        if company is None:
            raise serializers.ValidationError({"company_id": "A company is required."})
        # Every primary-location switch takes the same parent lock, including
        # PATCH requests that omit companyId.
        Company.objects.select_for_update().get(pk=company.pk)
        if serializer.validated_data.get("is_primary", False):
            previous = CompanyLocation.objects.filter(
                company=company, is_primary=True, is_archived=False
            )
            if instance:
                previous = previous.exclude(pk=instance.pk)
            for location in previous:
                location.is_primary = False
                location.updated_by = self.request.user
                location.save()

    def perform_create(self, serializer):
        self._prepare_primary(serializer)
        super().perform_create(serializer)

    def perform_update(self, serializer):
        self._prepare_primary(serializer)
        super().perform_update(serializer)


class CompanyLicenceViewSet(CorporateViewSet):
    queryset = CompanyLicence.objects.select_related("company")
    serializer_class = CompanyLicenceSerializer
    permission_resource = "company_licence"
    filterset_class = LicenceFilter
    search_fields = ("name", "number", "company__registered_name")
    ordering_fields = ("id", "name", "expiry_date_bs", "created_at")


class CompanyStakeholderViewSet(CorporateViewSet):
    queryset = CompanyStakeholder.objects.select_related("company", "client")
    serializer_class = CompanyStakeholderSerializer
    permission_resource = "company_stakeholder"
    filterset_class = StakeholderFilter
    search_fields = ("client__full_name", "company__registered_name")
    ordering_fields = ("id", "created_at", "role")


class CompanyNoteViewSet(CorporateViewSet):
    queryset = CompanyNote.objects.select_related("company", "created_by")
    serializer_class = CompanyNoteSerializer
    permission_resource = "company_note"
    filterset_class = NoteFilter
    search_fields = ("content", "company__registered_name")
    ordering_fields = ("id", "created_at", "updated_at")
