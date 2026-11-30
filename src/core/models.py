from django.core.exceptions import ValidationError
from django.core.validators import URLValidator
from django.db import models

from src.base.corporate import CorporateRecord


class OrganizationDetails(CorporateRecord):
    """The workspace's own organization, separate from its CRM companies."""

    business_name_fields = ("name",)

    id = models.PositiveSmallIntegerField(primary_key=True, default=1, editable=False)
    name = models.CharField(max_length=200)
    legal_name = models.CharField(max_length=255, blank=True)
    tagline = models.CharField(max_length=255, blank=True)
    registration_number = models.CharField(max_length=100, blank=True)
    pan = models.CharField(max_length=30, blank=True)
    vat = models.CharField(max_length=30, blank=True)
    email = models.EmailField(blank=True)
    phone = models.CharField(max_length=30, blank=True)
    website_url = models.URLField(
        max_length=500, blank=True, validators=[URLValidator(schemes=["http", "https"])]
    )
    address = models.CharField(max_length=500, blank=True)
    logo_url = models.URLField(
        max_length=500, blank=True, validators=[URLValidator(schemes=["http", "https"])]
    )

    class Meta(CorporateRecord.Meta):
        verbose_name = "organization details"
        verbose_name_plural = "organization details"
        constraints = (
            models.CheckConstraint(condition=models.Q(id=1), name="core_single_organization"),
            models.CheckConstraint(
                condition=models.Q(is_active=True, is_archived=False),
                name="core_organization_always_live",
            ),
        )

    def clean(self):
        super().clean()
        errors = {}
        if self.pk != 1:
            errors["id"] = "Only one organization profile is allowed per workspace."
        if self.is_archived or not self.is_active:
            errors["is_archived"] = "Organization details cannot be archived or disabled."
        if errors:
            raise ValidationError(errors)

    def __str__(self):
        return self.name
