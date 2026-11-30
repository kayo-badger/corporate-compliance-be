from django.urls import include, path
from rest_framework.routers import DefaultRouter

from .views import ServiceCategoryViewSet, ServiceViewSet

router = DefaultRouter(trailing_slash=False)
router.register("categories", ServiceCategoryViewSet, basename="catalog-categories")
router.register("services", ServiceViewSet, basename="catalog-services")

urlpatterns = [path("", include(router.urls))]
