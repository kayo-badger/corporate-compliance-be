from django.conf import settings
from django.core.exceptions import ValidationError
from django.core.validators import MinValueValidator
from django.db import models
from django.db.models.functions import Lower

from src.base.corporate import CorporateRecord, choices, nonnegative
from src.base.names import title_case_name

from .validators import validate_brand_colors, validate_bs_date, validate_past_date


class District(models.Model):
    name = models.CharField(max_length=100, unique=True)

    class Meta:
        ordering = ("name",)

    def clean_fields(self, exclude=None):
        if isinstance(self.name, str) and "name" not in (exclude or ()):
            self.name = title_case_name(self.name)
        super().clean_fields(exclude=exclude)

    def save(self, *args, **kwargs):
        self.full_clean()
        return super().save(*args, **kwargs)

    def __str__(self):
        return self.name


class ProtectedCRMRecord(CorporateRecord):
    class Meta(CorporateRecord.Meta):
        abstract = True

    @classmethod
    def with_delete_eligibility(cls):
        # Protected relations represent business records, including soft-archived rows.
        has_dependencies = models.Q()
        for relation in cls._meta.related_objects:
            if relation.on_delete is models.PROTECT:
                linked = relation.related_model.objects.filter(
                    **{relation.field.attname: models.OuterRef("pk")}
                )
                has_dependencies |= models.Q(models.Exists(linked))
        return cls.objects.annotate(can_delete=~has_dependencies)

    def archive_block_reason(self):
        # Fetch current eligibility after the delete endpoint acquires the record lock.
        if (
            self.with_delete_eligibility()
            .filter(pk=self.pk, is_archived=False, can_delete=False)
            .exists()
        ):
            return f"This {self._meta.verbose_name} has linked records and cannot be deleted."
        return None

    def clean(self):
        super().clean()
        if self.is_archived and self.pk:
            reason = self.archive_block_reason()
            if reason:
                raise ValidationError({"is_archived": reason})


class Client(ProtectedCRMRecord):
    personal_name_fields = ("full_name",)

    full_name = models.CharField(max_length=200)
    citizenship_no = models.CharField(max_length=100, blank=True)
    phone = models.CharField(max_length=30)
    email = models.EmailField(blank=True)
    district = models.ForeignKey(District, on_delete=models.PROTECT, null=True, blank=True)
    address = models.CharField(max_length=500, blank=True)
    status = models.CharField(
        max_length=20, choices=choices("ACTIVE", "PROSPECT", "DORMANT"), default="ACTIVE"
    )
    relationship_owner = models.ForeignKey(
        settings.AUTH_USER_MODEL,
        on_delete=models.PROTECT,
        null=True,
        blank=True,
        related_name="managed_clients",
    )

    class Meta(CorporateRecord.Meta):
        indexes = (
            models.Index(fields=["status", "is_archived"]),
            models.Index(fields=["full_name"]),
        )

    def __str__(self):
        return self.full_name


class CompanyCategory(ProtectedCRMRecord):
    business_name_fields = ("name",)
    seed_key = models.SlugField(max_length=100, unique=True, null=True, blank=True, editable=False)
    name = models.CharField(max_length=120)

    class Meta(CorporateRecord.Meta):
        ordering = ("name", "pk")
        constraints = (
            models.UniqueConstraint(
                Lower("name"),
                condition=models.Q(is_archived=False),
                name="crm_live_company_category_name",
            ),
        )

    def __str__(self):
        return self.name


class Company(ProtectedCRMRecord):
    category = models.ForeignKey(
        CompanyCategory, on_delete=models.PROTECT, related_name="companies", null=True, blank=True
    )
    tax_number_conflict = "Another company already uses this number as its PAN or VAT."
    business_name_fields = ("registered_name",)
    personal_name_fields = ("contact_person",)

    owner = models.ForeignKey(Client, on_delete=models.PROTECT, related_name="companies")
    registered_name = models.CharField(max_length=255)
    company_type = models.CharField(
        max_length=30,
        choices=choices(
            "PRIVATE_LIMITED", "SOLE_PROPRIETORSHIP", "PARTNERSHIP", "COOPERATIVE", "NGO"
        ),
    )
    registration_no = models.CharField(max_length=100, blank=True)
    pan = models.CharField(max_length=30, blank=True)
    vat = models.CharField(max_length=30, blank=True)
    fiscal_year_end = models.CharField(
        max_length=20,
        choices=[("Ashadha 31", "Ashadha 31"), ("Paush 30", "Paush 30")],
        default="Ashadha 31",
    )
    incorporation_date = models.DateField(null=True, blank=True, validators=[validate_past_date])
    website_url = models.URLField(max_length=500, blank=True)
    office_phone = models.CharField(max_length=30, blank=True)
    whatsapp = models.CharField(max_length=30, blank=True)
    email = models.EmailField(blank=True)
    contact_person = models.CharField(max_length=200, blank=True)
    registering_authority = models.CharField(max_length=255, blank=True)
    registering_office = models.CharField(max_length=255, blank=True)
    registration_date_bs = models.CharField(
        max_length=10, blank=True, validators=[validate_bs_date]
    )
    company_status = models.CharField(
        max_length=20, choices=choices("ACTIVE", "INACTIVE"), default="ACTIVE"
    )
    last_fy_audited = models.CharField(max_length=20, blank=True)
    last_annual_return_filed = models.CharField(max_length=20, blank=True)
    paid_up_capital = models.DecimalField(
        max_digits=18, decimal_places=2, null=True, blank=True, validators=[MinValueValidator(0)]
    )
    currency = models.CharField(max_length=3, default="NPR")
    turnover_band = models.CharField(
        max_length=40,
        blank=True,
        choices=choices(
            "UNDER_TWENTY_LAKH",
            "TWENTY_LAKH_TO_ONE_CRORE",
            "ONE_CRORE_TO_FIVE_CRORE",
            "ABOVE_FIVE_CRORE",
        ),
    )
    employee_band = models.CharField(
        max_length=40,
        blank=True,
        choices=choices(
            "ONE_TO_FIVE",
            "SIX_TO_TWENTY",
            "TWENTY_ONE_TO_FIFTY",
            "FIFTY_ONE_TO_ONE_HUNDRED",
            "ABOVE_ONE_HUNDRED",
        ),
    )
    social_security_registered = models.BooleanField(null=True, blank=True)
    facebook_page_url = models.URLField(max_length=500, blank=True)
    logo_url = models.URLField(max_length=500, blank=True)
    brand_colors = models.JSONField(default=list, blank=True, validators=[validate_brand_colors])

    class Meta(CorporateRecord.Meta):
        constraints = (
            models.UniqueConstraint(
                Lower("registration_no"),
                condition=models.Q(is_archived=False) & ~models.Q(registration_no=""),
                name="crm_company_live_registration",
            ),
            models.CheckConstraint(
                condition=nonnegative("paid_up_capital"), name="crm_company_capital_nonnegative"
            ),
        )
        indexes = (models.Index(fields=["registered_name"]),)

    def clean(self):
        super().clean()
        numbers = {
            field: value.strip().lower()
            for field in ("pan", "vat")
            if (value := getattr(self, field)) and value.strip()
        }
        if numbers:
            taken = set(
                CompanyTaxIdentifier.objects.filter(number__in=numbers.values())
                .exclude(company_id=self.pk)
                .values_list("number", flat=True)
            )
            errors = {
                field: self.tax_number_conflict for field, key in numbers.items() if key in taken
            }
            if errors:
                raise ValidationError(errors)

    def __str__(self):
        return self.registered_name


class CompanyTaxIdentifier(models.Model):
    """Tenant-local PAN/VAT ownership, maintained by the company table trigger."""

    number = models.CharField(max_length=30, primary_key=True)
    company = models.ForeignKey(Company, on_delete=models.CASCADE, related_name="+")


class CompanyLocation(CorporateRecord):
    company = models.ForeignKey(Company, on_delete=models.PROTECT, related_name="locations")
    province = models.CharField(
        max_length=30,
        blank=True,
        choices=choices(
            "KOSHI", "MADHESH", "BAGMATI", "GANDAKI", "LUMBINI", "KARNALI", "SUDURPASHCHIM"
        ),
    )
    district = models.ForeignKey(District, on_delete=models.PROTECT, null=True, blank=True)
    municipality_ward = models.CharField(max_length=500, blank=True)
    sector = models.CharField(max_length=255, blank=True)
    is_primary = models.BooleanField(default=False)

    class Meta(CorporateRecord.Meta):
        constraints = (
            models.UniqueConstraint(
                fields=["company"],
                condition=models.Q(is_primary=True, is_archived=False),
                name="crm_one_primary_location",
            ),
        )

    def __str__(self):
        return f"{self.company_id}: {self.municipality_ward}"


class CompanyLicence(CorporateRecord):
    business_name_fields = ("name",)

    company = models.ForeignKey(Company, on_delete=models.PROTECT, related_name="licences")
    name = models.CharField(max_length=200)
    number = models.CharField(max_length=100)
    expiry_date_bs = models.CharField(max_length=10, blank=True, validators=[validate_bs_date])

    class Meta(CorporateRecord.Meta):
        constraints = (
            models.UniqueConstraint(
                "company",
                Lower("number"),
                condition=models.Q(is_archived=False),
                name="crm_live_licence_number",
            ),
        )

    def __str__(self):
        return f"{self.name}: {self.number}"


class CompanyStakeholder(CorporateRecord):
    company = models.ForeignKey(Company, on_delete=models.PROTECT, related_name="stakeholders")
    client = models.ForeignKey(Client, on_delete=models.PROTECT, related_name="stakeholdings")
    role = models.CharField(
        max_length=30,
        choices=choices("SHAREHOLDER", "DIRECTOR", "MANAGING_DIRECTOR", "CHAIRPERSON", "PARTNER"),
    )

    class Meta(CorporateRecord.Meta):
        constraints = (
            models.UniqueConstraint(
                fields=["company", "client", "role"],
                condition=models.Q(is_archived=False),
                name="crm_live_stakeholder_role",
            ),
        )

    def __str__(self):
        return f"{self.company_id}: {self.client_id} ({self.role})"


class CompanyNote(CorporateRecord):
    company = models.ForeignKey(Company, on_delete=models.PROTECT, related_name="notes")
    content = models.TextField(max_length=2000)

    def __str__(self):
        return self.content[:80]
