from django.db import IntegrityError, connection, transaction
from django.db.models import Count, Q
from django.shortcuts import get_object_or_404
from drf_spectacular.utils import extend_schema
from rest_framework import generics, status
from rest_framework.exceptions import PermissionDenied
from rest_framework.permissions import IsAuthenticated
from rest_framework.response import Response

from src.catalog.models import Service
from src.communications.models import Enquiry, Interaction
from src.crm.models import Client, Company
from src.engagements.models import Engagement
from src.libs.corporate import Conflict, CorporatePermission
from src.libs.permissions import get_permissions_for_user, is_staff_account
from src.user.models import User
from tenants.models import Tenant

from .models import OrganizationDetails
from .serializers import DashboardSummarySerializer, OrganizationDetailsSerializer


class OrganizationDetailsView(generics.GenericAPIView):
    """Read, initialize, or edit the current workspace's organization profile."""

    queryset = OrganizationDetails.objects.all()
    serializer_class = OrganizationDetailsSerializer
    permission_classes = (CorporatePermission,)
    permission_resource = "organization_details"
    filter_backends = ()
    pagination_class = None
    http_method_names = ("get", "post", "patch", "head", "options")

    def get(self, request):
        instance = get_object_or_404(self.get_queryset(), pk=1)
        return Response(self.get_serializer(instance).data)

    @extend_schema(responses={201: OrganizationDetailsSerializer})
    @transaction.atomic
    def post(self, request):
        # A stable parent lock serializes first-time setup as well as edits;
        # the singleton constraint independently prevents a second profile.
        Tenant.objects.select_for_update().get(schema_name=connection.schema_name)
        if self.get_queryset().exists():
            raise Conflict("Organization details already exist. Use PATCH to edit them.")
        serializer = self.get_serializer(data=request.data)
        serializer.is_valid(raise_exception=True)
        serializer.save(created_by=request.user)
        return Response(serializer.data, status=status.HTTP_201_CREATED)

    @transaction.atomic
    def patch(self, request):
        Tenant.objects.select_for_update().get(schema_name=connection.schema_name)
        instance = get_object_or_404(self.get_queryset().select_for_update(), pk=1)
        serializer = self.get_serializer(instance, data=request.data, partial=True)
        serializer.is_valid(raise_exception=True)
        serializer.save(updated_by=request.user)
        return Response(serializer.data)

    def handle_exception(self, exc):
        if isinstance(exc, IntegrityError):
            exc = Conflict("Organization details changed. Reload and try again.")
        return super().handle_exception(exc)


class DashboardSummaryView(generics.GenericAPIView):
    """Workspace counts scoped to the signed-in account's individual view capabilities."""

    permission_classes = (IsAuthenticated,)
    serializer_class = DashboardSummarySerializer
    pagination_class = None
    filter_backends = ()

    def get(self, request):
        if not is_staff_account(request.user):
            raise PermissionDenied()
        permissions = get_permissions_for_user(request.user)

        def can_view(resource):
            return request.user.is_superuser or f"view_{resource}" in permissions

        summary = {}
        for resource, key, model in (
            ("client", "total_clients", Client),
            ("company", "total_companies", Company),
            ("enquiry_log", "total_enquiries", Enquiry),
            ("log_interaction", "total_interactions", Interaction),
            ("user", "total_users", User),
        ):
            if can_view(resource) and (model is not User or "view_user_role" in permissions):
                records = model.objects.filter(is_archived=False)
                if model is User:
                    records = records.exclude(roles__codename="STUDENT")
                summary[key] = records.count()

        if can_view("service"):
            summary.update(
                Service.objects.filter(is_archived=False).aggregate(
                    total_services=Count("pk"),
                    active_services=Count("pk", filter=Q(status="ACTIVE")),
                )
            )

        if can_view("company_service"):
            counts = dict(
                Engagement.objects.filter(is_archived=False)
                .order_by()
                .values_list("status")
                .annotate(total=Count("pk"))
            )
            summary["total_engagements"] = sum(counts.values())
            summary["total_engagements_section"] = {
                status.lower(): counts.get(status, 0)
                for status, _ in Engagement._meta.get_field("status").choices
            }
        return Response(self.get_serializer(summary).data)
