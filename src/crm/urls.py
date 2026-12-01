from django.urls import include, path
from rest_framework.routers import DefaultRouter

from .views import (
    ClientViewSet,
    CompanyCategoryViewSet,
    CompanyLicenceViewSet,
    CompanyLocationViewSet,
    CompanyNoteViewSet,
    CompanyStakeholderViewSet,
    CompanyViewSet,
    DistrictListView,
)

router = DefaultRouter(trailing_slash=False)
router.register("clients", ClientViewSet, basename="crm-clients")
router.register("companies", CompanyViewSet, basename="crm-companies")
router.register("company-categories", CompanyCategoryViewSet, basename="crm-company-categories")
router.register("company-locations", CompanyLocationViewSet, basename="crm-company-locations")
router.register("company-licences", CompanyLicenceViewSet, basename="crm-company-licences")
router.register(
    "company-stakeholders", CompanyStakeholderViewSet, basename="crm-company-stakeholders"
)
router.register("company-notes", CompanyNoteViewSet, basename="crm-company-notes")

urlpatterns = [path("", include(router.urls))]
urlpatterns.append(path("districts", DistrictListView.as_view(), name="district-list"))
