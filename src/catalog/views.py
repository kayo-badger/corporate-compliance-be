from django.db import transaction
from drf_spectacular.utils import extend_schema, inline_serializer
from rest_framework import serializers
from rest_framework.decorators import action
from rest_framework.response import Response

from src.libs.corporate import Conflict, CorporateViewSet

from .filters import CategoryFilter, ServiceFilter
from .models import Service, ServiceCategory
from .serializers import ServiceCategorySerializer, ServiceReorderSerializer, ServiceSerializer


class ServiceCategoryViewSet(CorporateViewSet):
    queryset = ServiceCategory.objects.all()
    serializer_class = ServiceCategorySerializer
    permission_resource = "service_category"
    filterset_class = CategoryFilter
    search_fields = ("name", "description")
    ordering_fields = ("id", "name", "created_at")

    def check_archive(self, instance):
        if instance.services.filter(is_archived=False).exists():
            raise Conflict("Move or delete this category's services first.")


class ServiceViewSet(CorporateViewSet):
    queryset = Service.objects.select_related("category")
    serializer_class = ServiceSerializer
    permission_resource = "service"
    filterset_class = ServiceFilter
    search_fields = ("name", "description", "category__name")
    ordering_fields = ("id", "name", "sort_order", "firm_fee", "created_at")
    ordering = ("sort_order", "name", "id")

    def check_archive(self, instance):
        if instance.engagements.filter(
            is_archived=False, status__in=["PENDING", "IN_PROGRESS"]
        ).exists():
            raise Conflict("Complete or cancel this service's open engagements first.")
        if instance.enquiries.filter(is_archived=False).exclude(status="APPROVED").exists():
            raise Conflict("Resolve this service's enquiries before deleting it.")

    def _set_status(self, state):
        service = self.get_object()
        service.status = state
        service.updated_by = self.request.user
        service.save()
        return Response(self.get_serializer(service).data)

    @extend_schema(request=None, responses=ServiceSerializer)
    @action(detail=True, methods=["post"])
    @transaction.atomic
    def archive(self, request, *args, **kwargs):
        return self._set_status("ARCHIVED")

    @extend_schema(request=None, responses=ServiceSerializer)
    @action(detail=True, methods=["post"])
    @transaction.atomic
    def restore(self, request, *args, **kwargs):
        return self._set_status("ACTIVE")

    @extend_schema(
        request=ServiceReorderSerializer,
        responses=inline_serializer(
            name="ServiceReorderResult", fields={"message": serializers.CharField()}
        ),
        description="Set zero-based sortOrder for the supplied services in one transaction. Other services retain their order; ties use name and id.",
    )
    @action(detail=False, methods=["post"])
    @transaction.atomic
    def reorder(self, request):
        payload = ServiceReorderSerializer(data=request.data)
        payload.is_valid(raise_exception=True)
        ids = payload.validated_data["ordered_ids"]
        records = {row.pk: row for row in self.get_queryset().filter(pk__in=ids).order_by("id")}
        if len(records) != len(ids):
            raise serializers.ValidationError(
                {"ordered_ids": "Some services are unavailable in this workspace."}
            )
        for order, pk in enumerate(ids):
            service = records[pk]
            service.sort_order = order
            service.updated_by = request.user
            service.save()
        return Response({"message": "Service order updated."})
