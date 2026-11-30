from django.contrib import admin
from simple_history.admin import SimpleHistoryAdmin

from src.libs.corporate import CorporateAdminMixin

from .models import Service, ServiceCategory


class CorporateAdmin(CorporateAdminMixin, SimpleHistoryAdmin):
    list_display = ("id", "__str__", "is_archived", "created_at")
    list_filter = ("is_archived",)


admin.site.register(ServiceCategory, CorporateAdmin)
admin.site.register(Service, CorporateAdmin)
