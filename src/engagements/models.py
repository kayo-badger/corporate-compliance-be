from django.conf import settings
from django.core.exceptions import ValidationError
from django.core.validators import MinValueValidator
from django.db import models
from django.utils import timezone

from src.base.corporate import CorporateRecord, choices, nonnegative
from src.crm.models import Company


class Engagement(CorporateRecord):
    company = models.ForeignKey("crm.Company", on_delete=models.PROTECT, related_name="engagements")
    service = models.ForeignKey(
        "catalog.Service", on_delete=models.PROTECT, related_name="engagements"
    )
    assigned_staff = models.ForeignKey(
        settings.AUTH_USER_MODEL,
        on_delete=models.PROTECT,
        null=True,
        blank=True,
        related_name="engagements",
    )
    status = models.CharField(
        max_length=20,
        choices=choices("PENDING", "IN_PROGRESS", "COMPLETED", "CANCELLED"),
        default="PENDING",
    )
    priority = models.CharField(
        max_length=10, choices=choices("HIGH", "MEDIUM", "LOW"), default="LOW"
    )
    start_date = models.DateField(null=True, blank=True)
    board_position = models.PositiveIntegerField(null=True, blank=True)
    completed_at = models.DateTimeField(null=True, blank=True)
    agreed_fee = models.DecimalField(
        max_digits=14, decimal_places=2, null=True, blank=True, validators=[MinValueValidator(0)]
    )
    currency = models.CharField(max_length=3, default="NPR")

    class Meta(CorporateRecord.Meta):
        constraints = (
            models.CheckConstraint(
                condition=nonnegative("agreed_fee"), name="engagement_agreed_fee_nonnegative"
            ),
            models.CheckConstraint(
                condition=models.Q(status="COMPLETED", completed_at__isnull=False)
                | (~models.Q(status="COMPLETED") & models.Q(completed_at__isnull=True)),
                name="engagement_completion_consistent",
            ),
            models.UniqueConstraint(
                fields=["company", "service"],
                condition=models.Q(is_archived=False, status__in=["PENDING", "IN_PROGRESS"]),
                name="engagement_one_open_service",
            ),
        )
        indexes = (
            models.Index(fields=["status", "assigned_staff"]),
            models.Index(fields=["company", "is_archived"]),
        )

    def clean(self):
        super().clean()
        errors = {}
        if (
            not self.is_archived
            and self.status in {"PENDING", "IN_PROGRESS"}
            and self.company_id
            and Company.objects.filter(pk=self.company_id, is_archived=True).exists()
        ):
            errors["company"] = "Open engagements require a live company."
        if self.status == "COMPLETED":
            if not self.completed_at:
                errors["completed_at"] = "Completion time is required for completed engagements."
            elif self.completed_at > timezone.now():
                errors["completed_at"] = "Completion time cannot be in the future."
            elif self.start_date and timezone.localdate(self.completed_at) < self.start_date:
                errors["completed_at"] = "Completion cannot precede the start date."
        elif self.completed_at:
            errors["completed_at"] = "Only completed engagements may have a completion time."
        if errors:
            raise ValidationError(errors)

    def __str__(self):
        return f"{self.company_id}: {self.service_id} ({self.status})"
