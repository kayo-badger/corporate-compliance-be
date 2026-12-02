from calendar import monthrange
from datetime import timedelta

from django.core.exceptions import ValidationError
from django.core.validators import MinValueValidator, RegexValidator
from django.db import models
from django.db.models.functions import Lower

from src.base.corporate import CorporateRecord, choices, nonnegative


class ServiceCategory(CorporateRecord):
    business_name_fields = ("name",)

    seed_key = models.SlugField(max_length=100, unique=True, null=True, blank=True, editable=False)
    name = models.CharField(max_length=120)
    description = models.CharField(max_length=300, blank=True)

    class Meta(CorporateRecord.Meta):
        constraints = (
            models.UniqueConstraint(
                Lower("name"),
                condition=models.Q(is_archived=False),
                name="catalog_live_category_name",
            ),
        )

    def __str__(self):
        return self.name


class Service(CorporateRecord):
    business_name_fields = ("name",)
    delete_conflict = (
        "This service is linked to an engagement, enquiry or bill and cannot be deleted."
    )

    seed_key = models.SlugField(max_length=100, unique=True, null=True, blank=True, editable=False)
    name = models.CharField(max_length=120)
    category = models.ForeignKey(
        ServiceCategory, on_delete=models.PROTECT, related_name="services", null=True, blank=True
    )
    description = models.CharField(max_length=1000, blank=True)
    status = models.CharField(
        max_length=20, choices=choices("ACTIVE", "ARCHIVED"), default="ACTIVE"
    )
    fee_type = models.CharField(
        max_length=30,
        choices=choices("FIXED", "HOURLY", "QUOTE", "PASSTHROUGH_ONLY"),
        default="QUOTE",
    )
    firm_fee = models.DecimalField(
        max_digits=14, decimal_places=2, null=True, blank=True, validators=[MinValueValidator(0)]
    )
    currency = models.CharField(
        max_length=3,
        default="NPR",
        validators=[RegexValidator(r"^[A-Z]{3}$", "Use a three-letter uppercase currency code.")],
    )
    typical_duration_min = models.PositiveIntegerField(
        null=True, blank=True, validators=[MinValueValidator(1)]
    )
    typical_duration_max = models.PositiveIntegerField(
        null=True, blank=True, validators=[MinValueValidator(1)]
    )
    typical_duration_unit = models.CharField(
        max_length=10, blank=True, choices=choices("HOURS", "DAYS", "WEEKS", "MONTHS")
    )
    government_body = models.CharField(
        max_length=20,
        choices=choices("OCR", "IRD", "DOI", "DCSI", "WARD", "SWC", "DAO", "OTHER", "NONE"),
        default="NONE",
    )
    sort_order = models.PositiveIntegerField(default=0)

    class Meta(CorporateRecord.Meta):
        ordering = ("sort_order", "name", "id")
        constraints = (
            models.UniqueConstraint(
                Lower("name"),
                condition=models.Q(is_archived=False),
                name="catalog_live_service_name",
            ),
            models.CheckConstraint(
                condition=nonnegative("firm_fee"), name="catalog_firm_fee_nonnegative"
            ),
            models.CheckConstraint(
                condition=models.Q(typical_duration_min__isnull=True)
                | models.Q(typical_duration_max__isnull=True)
                | models.Q(typical_duration_max__gte=models.F("typical_duration_min")),
                name="catalog_duration_order",
            ),
            models.CheckConstraint(
                condition=(
                    models.Q(fee_type="FIXED", firm_fee__isnull=False) | ~models.Q(fee_type="FIXED")
                ),
                name="catalog_fixed_fee_required",
            ),
        )

    def delivery_date(self, start):
        maximum = self.typical_duration_max
        if not maximum:
            return None
        try:
            if self.typical_duration_unit == "MONTHS":
                year, month = divmod(start.year * 12 + start.month - 1 + maximum, 12)
                return start.replace(
                    year=year, month=month + 1, day=min(start.day, monthrange(year, month + 1)[1])
                )
            if self.typical_duration_unit == "HOURS":
                return start + timedelta(days=(maximum + 23) // 24)
            if self.typical_duration_unit == "WEEKS":
                return start + timedelta(weeks=maximum)
            if self.typical_duration_unit == "DAYS":
                return start + timedelta(days=maximum)
        except (OverflowError, ValueError):
            # Imported estimates can exceed the supported calendar.
            return None
        return None

    @classmethod
    def with_delete_eligibility(cls):
        from src.billing.models import BillLine
        from src.communications.models import Enquiry
        from src.engagements.models import Engagement

        service_id = models.OuterRef("pk")
        return cls.objects.annotate(
            can_delete=~models.Exists(Engagement.objects.filter(service_id=service_id))
            & ~models.Exists(Enquiry.objects.filter(service_id=service_id))
            & ~models.Exists(BillLine.objects.filter(service_id=service_id))
        )

    def deletion_blocked(self):
        return (
            self.with_delete_eligibility()
            .filter(pk=self.pk, is_archived=False, can_delete=False)
            .exists()
        )

    def clean(self):
        super().clean()
        errors = {}
        if self.is_archived and self.pk and self.deletion_blocked():
            errors["is_archived"] = self.delete_conflict
        if self.fee_type == "FIXED" and self.firm_fee is None:
            errors["firm_fee"] = "A fixed firm fee is required."
        if self.fee_type != "FIXED" and self.firm_fee is not None:
            errors["firm_fee"] = "Firm fee must be empty unless the fee type is FIXED."
        if (
            self.typical_duration_min is not None
            and self.typical_duration_max is not None
            and self.typical_duration_min > self.typical_duration_max
        ):
            errors["typical_duration_max"] = (
                "Maximum duration cannot be less than minimum duration."
            )
        if (
            self.typical_duration_min or self.typical_duration_max
        ) and not self.typical_duration_unit:
            errors["typical_duration_unit"] = "A duration unit is required."
        if errors:
            raise ValidationError(errors)

    def __str__(self):
        return self.name
