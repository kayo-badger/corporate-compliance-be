from django.contrib import admin
from simple_history.admin import SimpleHistoryAdmin

from src.libs.corporate import CorporateAdminMixin

from .models import Enquiry, Interaction


class CorporateAdmin(CorporateAdminMixin, SimpleHistoryAdmin):
    list_display = ("id", "__str__", "is_archived", "created_at")
    list_filter = ("is_archived",)


admin.site.register(Enquiry, CorporateAdmin)
admin.site.register(Interaction, CorporateAdmin)
