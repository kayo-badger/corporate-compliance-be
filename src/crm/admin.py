from django.contrib import admin
from simple_history.admin import SimpleHistoryAdmin

from src.libs.corporate import CorporateAdminMixin

from .models import (
    Client,
    Company,
    CompanyCategory,
    CompanyLicence,
    CompanyLocation,
    CompanyNote,
    CompanyStakeholder,
)


class CorporateAdmin(CorporateAdminMixin, SimpleHistoryAdmin):
    list_display = ("id", "__str__", "is_archived", "created_at")
    list_filter = ("is_archived",)


admin.site.register(Client, CorporateAdmin)
admin.site.register(Company, CorporateAdmin)
admin.site.register(CompanyCategory, CorporateAdmin)
admin.site.register(CompanyLocation, CorporateAdmin)
admin.site.register(CompanyLicence, CorporateAdmin)
admin.site.register(CompanyStakeholder, CorporateAdmin)
admin.site.register(CompanyNote, CorporateAdmin)
