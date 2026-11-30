from django.urls import include, path

app_label = ["internal"]

urlpatterns = [
    path("core/", include("src.core.urls")),
    path("crm/", include("src.crm.urls")),
    path("catalog/", include("src.catalog.urls")),
    path("engagements/", include("src.engagements.urls")),
    path("billing/", include("src.billing.urls")),
    path("communications/", include("src.communications.urls")),
    path("user-mod/", include("src.user.urls"), name="user-mod"),
    path("audit-mod/", include("src.audit.urls"), name="audit-mod"),
]
