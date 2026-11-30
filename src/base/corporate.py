"""Audited, soft-archived records shared by the corporate domain apps."""

from typing import ClassVar

from django.core.exceptions import ObjectDoesNotExist, ValidationError
from django.db import models
from simple_history.models import HistoricalRecords

from src.base.models import AuditInfoModel
from src.base.names import title_case_name


class CorporateRecord(AuditInfoModel):
    history = HistoricalRecords(inherit=True)
    personal_name_fields: ClassVar[tuple[str, ...]] = ()
    business_name_fields: ClassVar[tuple[str, ...]] = ()

    class Meta:
        abstract = True
        ordering: ClassVar[tuple[str, ...]] = ("-id",)

    def clean(self):
        super().clean()
        # Existing references remain valid history after a staff account or parent
        # is archived. New/reassigned references must resolve to live tenant rows.
        if self.is_archived:
            return
        relations = [
            f
            for f in self._meta.fields
            if isinstance(f, models.ForeignKey) and f.name not in {"created_by", "updated_by"}
        ]
        previous = None
        if not self._state.adding:
            previous = (
                type(self)
                .objects.filter(pk=self.pk)
                .values(*(f.attname for f in relations))
                .first()
            )
        errors = {}
        for field in relations:
            value = getattr(self, field.attname)
            if value is None or (previous and previous[field.attname] == value):
                continue
            try:
                related = getattr(self, field.name)
            except ObjectDoesNotExist:
                errors[field.name] = "Select an existing record in this workspace."
                continue
            if getattr(related, "is_archived", False):
                errors[field.name] = "Archived records cannot be assigned."
            if field.remote_field.model._meta.label_lower == "user.user" and (
                not related.is_active or related.must_change_password
            ):
                errors[field.name] = (
                    "Select an active staff account with a completed password setup."
                )
            if related._meta.label_lower == "catalog.service" and related.status != "ACTIVE":
                errors[field.name] = "Select an active catalogue service."
        if errors:
            raise ValidationError(errors)

    def normalize_changed_names(self, update_fields):
        proposed = {}
        for field in (*self.personal_name_fields, *self.business_name_fields):
            if update_fields is not None and field not in update_fields:
                continue
            value = getattr(self, field)
            if isinstance(value, str):
                formatted = title_case_name(value, business=field in self.business_name_fields)
                if formatted != value:
                    proposed[field] = formatted
        if not proposed:
            return
        # Preserve imported spellings when a different field is edited or archived.
        previous = {}
        if not self._state.adding:
            previous = type(self).objects.filter(pk=self.pk).values(*proposed).first() or {}
        for field, formatted in proposed.items():
            if getattr(self, field) != previous.get(field):
                setattr(self, field, formatted)

    def save(self, *args, **kwargs):
        self.normalize_changed_names(kwargs.get("update_fields"))
        for field in self._meta.fields:
            value = getattr(self, field.attname)
            if isinstance(field, models.CharField) and isinstance(value, str):
                setattr(self, field.attname, value.strip())
        self.full_clean()
        self._history_user = (
            self.created_by if self._state.adding else self.updated_by or self.created_by
        )
        return super().save(*args, **kwargs)


def choices(*values):
    return [(value, value.replace("_", " ").title()) for value in values]


def nonnegative(field):
    return models.Q(**{f"{field}__gte": 0}) | models.Q(**{f"{field}__isnull": True})
