import hashlib
import json
from datetime import date

from django.contrib.postgres.aggregates import StringAgg
from django.db import transaction
from django.db.models import OuterRef, Prefetch, Subquery
from drf_spectacular.utils import extend_schema
from rest_framework import serializers
from rest_framework.decorators import action
from rest_framework.exceptions import NotFound
from rest_framework.response import Response

from src.billing.models import BillLine
from src.billing.services import lock_key
from src.libs.corporate import Conflict, CorporateViewSet, lock_references

from .filters import EngagementFilter
from .models import Engagement
from .serializers import (
    EngagementCreateSerializer,
    EngagementReorderSerializer,
    EngagementSerializer,
)


class EngagementViewSet(CorporateViewSet):
    lookup_value_regex = r"\d+"
    queryset = Engagement.objects.select_related(
        "company", "service", "assigned_staff", "bill"
    ).prefetch_related(
        Prefetch(
            "bill__items", queryset=BillLine.objects.filter(is_archived=False), to_attr="live_items"
        )
    )
    serializer_class = EngagementSerializer
    permission_resource = "company_service"
    filterset_class = EngagementFilter
    search_fields = (
        "company__registered_name",
        "service__name",
        "current_service_names",
        "assigned_staff__full_name",
    )
    ordering_fields = (
        "id",
        "created_at",
        "start_date",
        "completed_at",
        "priority",
        "board_position",
    )

    def get_queryset(self):
        qs = super().get_queryset()
        if self.request.query_params.get("search"):
            descriptions = (
                BillLine.objects.filter(bill__engagement_id=OuterRef("pk"), is_archived=False)
                .values("bill_id")
                .annotate(names=StringAgg("description", delimiter=", "))
                .values("names")
            )
            qs = qs.alias(current_service_names=Subquery(descriptions))
        return qs

    @extend_schema(
        request=EngagementCreateSerializer,
        responses={201: EngagementSerializer, 200: EngagementSerializer},
    )
    @transaction.atomic
    def create(self, request, *args, **kwargs):
        data = request.data.copy()
        key = None
        fingerprint = ""
        if "request_key" in data:
            key = serializers.UUIDField().run_validation(data["request_key"])
            del data["request_key"]
            lock_key("engagement", key)
            fingerprint = hashlib.sha256(json.dumps(data, sort_keys=True).encode()).hexdigest()
            previous = Engagement.objects.filter(request_key=key).first()
            if previous:
                if (
                    previous.created_by_id != request.user.pk
                    or previous.request_hash != fingerprint
                ):
                    raise Conflict("This engagement request key was used for a different request.")
                if previous.is_archived:
                    raise Conflict("This engagement has already been archived.")
                return Response(self.get_serializer(previous).data)
        serializer = EngagementCreateSerializer(data=data, context=self.get_serializer_context())
        serializer.is_valid(raise_exception=True)
        engagement = serializer.save(
            created_by=request.user, request_key=key, request_hash=fingerprint
        )
        result = self.get_serializer(engagement).data
        return Response(result, status=201, headers=self.get_success_headers(result))

    def perform_update(self, serializer):
        values = dict(serializer.validated_data)
        state = values.get("status", serializer.instance.status)
        if state in {"PENDING", "IN_PROGRESS"}:
            # Serialize reopening with company archival, even when PATCH omits
            # companyId. Service catalogue archival preserves existing work.
            values.setdefault("company", serializer.instance.company)
        lock_references(values)
        serializer.validated_data.update(values)
        if state != serializer.instance.status:
            serializer.instance.board_position = None
        serializer.save(updated_by=self.request.user)

    @extend_schema(request=EngagementReorderSerializer, responses=EngagementSerializer)
    @action(detail=True, methods=["post"])
    @transaction.atomic
    def reorder(self, request, pk=None):
        payload = EngagementReorderSerializer(data=request.data)
        payload.is_valid(raise_exception=True)
        values = payload.validated_data
        # Lock in primary key order for concurrent moves, then use the current
        # positions after acquiring the locks. Hidden/filtered cards participate.
        rows = list(self.get_queryset().filter(status=values["status"]).order_by("pk"))
        by_id = {str(row.pk): row for row in rows}
        moved = by_id.get(str(pk))
        if moved is None:
            if not Engagement.objects.filter(pk=pk, is_archived=False).exists():
                raise NotFound()
            raise Conflict("This engagement changed columns. Refresh and try again.")
        anchor = by_id.get(str(values["anchor_id"]))
        if not anchor or anchor == moved:
            raise serializers.ValidationError({"anchor_id": "Select another card in this column."})
        rows.sort(
            key=lambda row: (
                row.board_position is None,
                row.board_position or 0,
                row.start_date is None,
                row.start_date or date.max,
                row.pk,
            )
        )
        rows.remove(moved)
        index = rows.index(anchor) + int(values["placement"] == "after")
        rows.insert(index, moved)
        for position, row in enumerate(rows):
            if position > index and row.board_position is None:
                break  # The remaining unranked suffix already sorts by date.
            if row.board_position != position:
                row.board_position = position
                row.updated_by = request.user
                row.save(update_fields=["board_position", "updated_at", "updated_by"])
        return Response(self.get_serializer(moved).data)
