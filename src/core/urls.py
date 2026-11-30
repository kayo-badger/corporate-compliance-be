from django.urls import path

from .views import DashboardSummaryView, OrganizationDetailsView

urlpatterns = [
    path("dashboard-summary", DashboardSummaryView.as_view(), name="dashboard-summary"),
    path("organization-details", OrganizationDetailsView.as_view(), name="organization-details"),
]
