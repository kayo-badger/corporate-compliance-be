from django.contrib import admin
from simple_history.admin import SimpleHistoryAdmin

from src.libs.corporate import CorporateAdminMixin

from .models import OrganizationDetails


@admin.register(OrganizationDetails)
class OrganizationDetailsAdmin(CorporateAdminMixin, SimpleHistoryAdmin):
    list_display = ("name", "email", "phone", "updated_at")

    def has_add_permission(self, request):
        return super().has_add_permission(request) and not OrganizationDetails.objects.exists()
