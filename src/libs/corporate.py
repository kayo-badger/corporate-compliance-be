"""Tenant-scoped CRUD, permissions, validation, and audit stamps for corporate apps."""

from copy import copy

from django.core.exceptions import ValidationError as ModelValidationError
from django.db import IntegrityError, connection, models, transaction
from django_tenants.utils import get_public_schema_name
from rest_framework import serializers
from rest_framework.exceptions import APIException
from rest_framework.filters import OrderingFilter, SearchFilter
from rest_framework.permissions import SAFE_METHODS
from rest_framework.viewsets import ModelViewSet

from src.libs.corporate_filters import CorporateFilterBackend
from src.libs.permissions import ModelPermission, get_permissions_for_user, is_staff_account

AUDIT_FIELDS = ("id", "uuid", "created_at", "updated_at", "created_by", "updated_by")


class Conflict(APIException):
    status_code = 409
    default_detail = "This operation conflicts with an existing record."
    default_code = "conflict"


class CorporatePermission(ModelPermission):
    """Resource capabilities apply tenant-wide, never across a schema boundary."""

    def has_permission(self, request, view):
        if connection.schema_name == get_public_schema_name() or not is_staff_account(request.user):
            return False
        if request.user.is_superuser:
            return True
        verb = {
            "GET": "view",
            "HEAD": "view",
            "OPTIONS": "view",
            "POST": "add",
            "PUT": "update",
            "PATCH": "update",
            "DELETE": "delete",
        }.get(request.method)
        if getattr(view, "action", "") in {"archive", "restore", "reorder"}:
            verb = "update"
        required = f"{verb}_{view.permission_resource}"
        return required in get_permissions_for_user(request.user)


class LiveRelatedField(serializers.PrimaryKeyRelatedField):
    def get_queryset(self):
        queryset = super().get_queryset()
        names = {field.name for field in queryset.model._meta.fields}
        if "is_archived" in names:
            queryset = queryset.filter(is_archived=False)
        if queryset.model._meta.label_lower == "user.user":
            queryset = (
                queryset.filter(is_active=True, must_change_password=False)
                .exclude(roles__codename="STUDENT")
                .distinct()
            )
        if queryset.model._meta.label_lower == "catalog.service":
            queryset = queryset.filter(status="ACTIVE")
        return queryset


class CorporateSerializer(serializers.ModelSerializer):
    """Reject typos/audit spoofing and validate effective PATCH state in the model."""

    def to_internal_value(self, data):
        extra = set(data) - set(self.fields)
        protected = {key for key in data if key in self.fields and self.fields[key].read_only}
        if extra or protected:
            raise serializers.ValidationError(
                dict.fromkeys(extra | protected, "This field is unknown or read-only.")
            )
        return super().to_internal_value(data)

    def validate(self, attrs):
        candidate = copy(self.instance) if self.instance else self.Meta.model()
        for name, value in attrs.items():
            setattr(candidate, name, value)
        if self.instance is None:
            candidate.created_by = self.context["request"].user
        try:
            candidate.full_clean(validate_unique=False, validate_constraints=False)
        except ModelValidationError as exc:
            detail = (
                exc.message_dict
                if hasattr(exc, "message_dict")
                else {"non_field_errors": exc.messages}
            )
            raise serializers.ValidationError(detail) from exc
        return attrs


def lock_references(values):
    """Prevent an archive/reassignment race between FK validation and saving."""
    for key, value in sorted(
        values.items(),
        key=lambda item: (
            # Billing and engagement creation lock the company before catalogue rows.
            0
            if isinstance(item[1], models.Model) and item[1]._meta.label_lower == "crm.company"
            else 1,
            item[1]._meta.db_table if isinstance(item[1], models.Model) else "",
            item[0],
        ),
    ):
        if isinstance(value, models.Model):
            current = type(value).objects.select_for_update().get(pk=value.pk)
            if (
                getattr(current, "is_archived", False)
                or (
                    current._meta.label_lower == "user.user"
                    and (not current.is_active or current.must_change_password)
                )
                or (current._meta.label_lower == "catalog.service" and current.status != "ACTIVE")
            ):
                raise serializers.ValidationError({key: "This record is no longer available."})
            values[key] = current


class CorporateViewSet(ModelViewSet):
    permission_classes = (CorporatePermission,)
    permission_resource = ""
    filter_backends = (CorporateFilterBackend, SearchFilter, OrderingFilter)
    ordering: tuple[str, ...] = ("-id",)
    http_method_names = ("get", "post", "patch", "delete", "head", "options")

    def get_queryset(self):
        queryset = super().get_queryset().filter(is_archived=False)
        if self.request.method not in SAFE_METHODS:
            queryset = queryset.select_for_update(of=("self",))
        return queryset

    @transaction.atomic
    def create(self, request, *args, **kwargs):
        return super().create(request, *args, **kwargs)

    @transaction.atomic
    def update(self, request, *args, **kwargs):
        return super().update(request, *args, **kwargs)

    @transaction.atomic
    def destroy(self, request, *args, **kwargs):
        return super().destroy(request, *args, **kwargs)

    def perform_create(self, serializer):
        lock_references(serializer.validated_data)
        serializer.save(created_by=self.request.user)

    def perform_update(self, serializer):
        lock_references(serializer.validated_data)
        serializer.save(updated_by=self.request.user)

    def check_archive(self, instance):
        """Subclasses protect live dependencies before soft archival."""

    def perform_destroy(self, instance):
        self.check_archive(instance)
        instance.is_archived = True
        instance.is_active = False
        instance.updated_by = self.request.user
        instance.save()

    def handle_exception(self, exc):
        if isinstance(exc, IntegrityError):
            exc = Conflict("A unique value or dependent record changed. Refresh and try again.")
        return super().handle_exception(exc)


class CorporateAdminMixin:
    readonly_fields = (*AUDIT_FIELDS, "is_active", "is_archived")

    def has_delete_permission(self, request, obj=None):
        return False

    def save_model(self, request, obj, form, change):
        if not change:
            obj.created_by = request.user
        else:
            obj.updated_by = request.user
        super().save_model(request, obj, form, change)
