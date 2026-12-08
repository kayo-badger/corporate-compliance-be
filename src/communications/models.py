from django.conf import settings
from django.db import models

from src.base.corporate import CorporateRecord, choices


class Enquiry(CorporateRecord):
    personal_name_fields = ("contact_name",)

    contact_name = models.CharField(max_length=120)
    contact_email = models.EmailField(max_length=150)
    contact_phone = models.CharField(max_length=30)
    contact_address = models.CharField(max_length=300, blank=True)
    service = models.ForeignKey(
        "catalog.Service", on_delete=models.PROTECT, related_name="enquiries"
    )
    assigned_staff = models.ForeignKey(
        settings.AUTH_USER_MODEL,
        on_delete=models.PROTECT,
        null=True,
        blank=True,
        related_name="enquiries",
    )
    description = models.TextField(max_length=2000, blank=True)
    status = models.CharField(
        max_length=30,
        choices=choices(
            "PENDING", "DOCUMENT_PENDING", "SUBMITTED", "GOVERNMENT_REVIEW", "APPROVED"
        ),
        default="PENDING",
    )

    class Meta(CorporateRecord.Meta):
        indexes = (models.Index(fields=["status", "assigned_staff"]),)

    def __str__(self):
        return self.contact_name


class Interaction(CorporateRecord):
    client = models.ForeignKey("crm.Client", on_delete=models.PROTECT, related_name="interactions")
    channel = models.CharField(
        max_length=20,
        choices=choices("CALL", "EMAIL", "Whats App", "VIBER", "IN_PERSON", "OFFICE_VISIT"),
    )
    subject = models.CharField(max_length=150)
    about = models.CharField(max_length=500, blank=True)
    description = models.TextField(max_length=5000, blank=True)
    follow_up_date = models.DateField(null=True, blank=True)

    class Meta(CorporateRecord.Meta):
        indexes = (models.Index(fields=["follow_up_date", "is_archived"]),)

    def __str__(self):
        return self.subject
