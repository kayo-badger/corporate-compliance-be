from django.conf import settings
from django.core.exceptions import ValidationError
from django.core.validators import MinValueValidator
from django.db import models, transaction
from django.utils import timezone

from src.base.corporate import CorporateRecord, choices, nonnegative
from src.crm.models import Company


class Engagement(CorporateRecord):
    request_key = models.UUIDField(null=True, blank=True, unique=True, editable=False)
    request_hash = models.CharField(max_length=64, blank=True, editable=False)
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

    def check_open_services(self, service_ids):
        if self.is_archived or self.status not in {"PENDING", "IN_PROGRESS"}:
            return
        others = (
            type(self)
            .objects.filter(
                company_id=self.company_id, is_archived=False, status__in=["PENDING", "IN_PROGRESS"]
            )
            .exclude(pk=self.pk)
        )
        if others.filter(
            models.Q(service_id__in=service_ids)
            | models.Q(bill__items__service_id__in=service_ids, bill__items__is_archived=False)
        ).exists():
            raise ValidationError(
                {
                    "items": "An open engagement already includes one of these services for this company."
                }
            )

    def save(self, *args, use_catalogue_fee=None, pricing=None, **kwargs):
        if not self._state.adding:
            fields = kwargs.get("update_fields")
            if (
                self.status in {"PENDING", "IN_PROGRESS"}
                and not self.is_archived
                and (
                    fields is None or {"status", "is_archived", "company", "service"} & set(fields)
                )
            ):
                with transaction.atomic():
                    Company.objects.select_for_update().get(pk=self.company_id)
                    bill = getattr(self, "bill", None)
                    ids = {self.service_id}
                    if bill:
                        ids.update(line.service_id for line in bill.current_items)
                    self.check_open_services(ids)
                    return super().save(*args, **kwargs)
            return super().save(*args, **kwargs)
        from src.billing.services import bill_new_engagement, get_company, price_engagement_lines
        from src.libs.corporate import lock_references

        with transaction.atomic():
            self.start_date = self.start_date or timezone.localdate()
            # Match billing's company-then-service lock order.
            self.company = get_company(self.company_id, lock=True)
            if pricing is not None:
                pricing["items"] = price_engagement_lines(pricing["items"])
            self.check_open_services(
                [item["service_id"] for item in pricing["items"]] if pricing else [self.service_id]
            )
            refs = {"service": self.service, "assigned_staff": self.assigned_staff}
            lock_references(refs)
            self.service = refs["service"]
            self.assigned_staff = refs["assigned_staff"]
            if use_catalogue_fee or (use_catalogue_fee is None and self.agreed_fee is None):
                self.agreed_fee = self.service.firm_fee
            self.currency = self.service.currency
            super().save(*args, **kwargs)
            bill_new_engagement(self, pricing)
