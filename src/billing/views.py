from typing import ClassVar

from django.db import connection
from django.db.models import CharField, Q, Value
from django.db.models.functions import Cast, Concat, ExtractYear, Greatest, Length, LPad
from django.shortcuts import get_object_or_404
from django_tenants.utils import get_public_schema_name
from djangorestframework_camel_case.util import underscoreize
from drf_spectacular.utils import extend_schema
from rest_framework import serializers as s
from rest_framework.decorators import action
from rest_framework.permissions import BasePermission
from rest_framework.response import Response
from rest_framework.viewsets import GenericViewSet

from src.catalog.models import Service, ServiceCategory
from src.catalog.serializers import CategoryBriefSerializer
from src.crm.models import Company
from src.libs.permissions import get_permissions_for_user, is_staff_account

from . import services
from .models import STATUSES, CompanyDiscount
from .serializers import (
    Amounts,
    BillInput,
    BillOutput,
    CompanyOption,
    DiscountInput,
    DiscountOutput,
    DraftIssueInput,
    PaymentInput,
    SummaryOutput,
    VoidInput,
    money_field,
)

READ = {"view_company_bill", "add_company_bill", "update_company_bill"}
DISCOUNTS = READ | {"manage_company_discount"}


class BillingPermission(BasePermission):
    def has_permission(self, request, view):
        if connection.schema_name == get_public_schema_name() or not is_staff_account(request.user):
            return False
        codes = view.capabilities.get(view.action, set())
        return request.user.is_superuser or bool(
            codes.intersection(get_permissions_for_user(request.user))
        )


class SearchFilters(s.Serializer):
    search = s.CharField(max_length=200, required=False, allow_blank=True)


class DiscountFilters(SearchFilters):
    company_id = s.IntegerField(min_value=1, required=False)


class BillFilters(DiscountFilters):
    status = s.ChoiceField(choices=STATUSES, required=False)
    from_date = s.DateField(required=False)
    to_date = s.DateField(required=False)

    def validate(self, attrs):
        if (
            attrs.get("from_date")
            and attrs.get("to_date")
            and attrs["from_date"] > attrs["to_date"]
        ):
            raise s.ValidationError({"to_date": "End date cannot precede start date."})
        return attrs


class ServiceOption(s.ModelSerializer):
    category = CategoryBriefSerializer(read_only=True, allow_null=True)
    firm_fee = money_field(allow_null=True)
    govt_fee = money_field(allow_null=True)

    class Meta:
        model = Service
        fields = ("id", "name", "category", "firm_fee", "govt_fee", "govt_fee_type")


def validated(serializer, data):
    instance = serializer(data=data)
    instance.is_valid(raise_exception=True)
    return instance.validated_data


class BillViewSet(GenericViewSet):
    lookup_value_regex = "[0-9]+"
    serializer_class = BillOutput
    permission_classes = (BillingPermission,)
    capabilities: ClassVar = {
        "list": READ,
        "retrieve": READ,
        "summary": READ,
        "create": {"add_company_bill"},
        "issue": {"add_company_bill"},
        "preview": {"add_company_bill"},
        "payments": {"update_company_bill"},
        "void": {"update_company_bill"},
        "companies": DISCOUNTS,
        "services": READ,
        "categories": {"manage_company_discount"},
    }

    def get_queryset(self):
        return services.bills()

    @extend_schema(parameters=[BillFilters])
    def list(self, request):
        data = validated(BillFilters, underscoreize(request.query_params))
        qs = self.get_queryset()
        if "from_date" in data or "to_date" in data:
            qs = qs.filter(is_draft=False)
        for field, lookup in (
            ("company_id", "company_id"),
            ("status", "payment_status"),
            ("from_date", "issue_date__gte"),
            ("to_date", "issue_date__lte"),
        ):
            if field in data:
                qs = qs.filter(**{lookup: data[field]})
        if search := data.get("search"):
            digits = Cast("pk", CharField())
            number = Concat(
                Value("BILL-"),
                Cast(ExtractYear("issue_date"), CharField()),
                Value("-"),
                LPad(digits, Greatest(Length(digits), Value(6)), Value("0")),
            )
            qs = qs.alias(number=number).filter(
                Q(number__icontains=search)
                | Q(company_name__icontains=search)
                | Q(client_name__icontains=search)
            )
        return self.get_paginated_response(BillOutput(self.paginate_queryset(qs), many=True).data)

    def retrieve(self, request, pk=None):
        return Response(BillOutput(self.get_object()).data)

    @extend_schema(request=BillInput, responses={201: BillOutput, 200: BillOutput})
    def create(self, request):
        pk, created = services.issue(validated(BillInput, request.data), request.user)
        return Response(
            BillOutput(self.get_queryset().get(pk=pk)).data, status=201 if created else 200
        )

    @extend_schema(request=DraftIssueInput, responses=BillOutput)
    @action(detail=True, methods=["post"])
    def issue(self, request, pk=None):
        services.issue_draft(pk, validated(DraftIssueInput, request.data), request.user)
        return self.retrieve(request, pk)

    @extend_schema(request=BillInput, responses=Amounts)
    @action(detail=False, methods=["post"])
    def preview(self, request):
        amounts = services.prepare_bill(validated(BillInput, request.data))[-1]
        return Response(Amounts(amounts).data)

    @extend_schema(responses=SummaryOutput)
    @action(detail=False, pagination_class=None)
    def summary(self, request):
        return Response(SummaryOutput(services.summary()).data)

    @extend_schema(request=PaymentInput, responses=BillOutput)
    @action(detail=True, methods=["post"])
    def payments(self, request, pk=None):
        services.record_payment(pk, validated(PaymentInput, request.data), request.user)
        return self.retrieve(request, pk)

    @extend_schema(request=VoidInput, responses=BillOutput)
    @action(detail=True, methods=["post"])
    def void(self, request, pk=None):
        services.void_bill(pk, validated(VoidInput, request.data)["reason"], request.user)
        return self.retrieve(request, pk)

    @extend_schema(parameters=[SearchFilters], responses=CompanyOption(many=True))
    @action(detail=False, url_path="options/companies", pagination_class=None)
    def companies(self, request):
        search = validated(SearchFilters, request.query_params).get("search", "")
        rows = (
            Company.objects.select_related("owner")
            .filter(is_archived=False, registered_name__icontains=search)
            .order_by("registered_name", "pk")[:30]
        )
        return Response(CompanyOption(rows, many=True).data)

    @extend_schema(parameters=[SearchFilters], responses=ServiceOption(many=True))
    @action(detail=False, url_path="options/services", pagination_class=None)
    def services(self, request):
        search = validated(SearchFilters, request.query_params).get("search", "")
        rows = (
            Service.objects.select_related("category")
            .filter(is_archived=False, status="ACTIVE", currency="NPR", name__icontains=search)
            .order_by("name", "pk")[:30]
        )
        return Response(ServiceOption(rows, many=True).data)

    @extend_schema(responses=CategoryBriefSerializer(many=True))
    @action(detail=False, url_path="options/categories", pagination_class=None)
    def categories(self, request):
        rows = ServiceCategory.objects.filter(is_archived=False).order_by("name")
        return Response(CategoryBriefSerializer(rows, many=True).data)


class DiscountViewSet(GenericViewSet):
    permission_classes = (BillingPermission,)
    serializer_class = DiscountOutput
    queryset = CompanyDiscount.objects.select_related("company", "category").order_by(
        "company__registered_name", "pk"
    )
    capabilities: ClassVar = {
        "list": DISCOUNTS,
        "retrieve": DISCOUNTS,
        "update": {"manage_company_discount"},
    }
    lookup_url_kwarg = "company_id"
    lookup_value_regex = "[0-9]+"

    @extend_schema(parameters=[DiscountFilters])
    def list(self, request):
        data = validated(DiscountFilters, underscoreize(request.query_params))
        rows = self.get_queryset().filter(
            company__registered_name__icontains=data.get("search", "")
        )
        if "company_id" in data:
            rows = rows.filter(company_id=data["company_id"])
        return self.get_paginated_response(
            DiscountOutput(self.paginate_queryset(rows), many=True).data
        )

    @extend_schema(responses={200: DiscountOutput, 204: None})
    def retrieve(self, request, company_id=None):
        get_object_or_404(Company, pk=company_id, is_archived=False)
        rule = self.get_queryset().filter(company_id=company_id).first()
        return Response(DiscountOutput(rule).data) if rule else Response(status=204)

    @extend_schema(request=DiscountInput, responses=DiscountOutput)
    def update(self, request, company_id=None):
        data = validated(DiscountInput, request.data)
        if data["company_id"] != int(company_id):
            raise s.ValidationError({"company_id": "Company must match the URL."})
        return Response(DiscountOutput(services.save_discount(data, request.user)).data)
