from django.urls import include, path
from rest_framework.routers import DefaultRouter

from .views import EngagementViewSet

router = DefaultRouter(trailing_slash=False)
router.register("", EngagementViewSet, basename="engagements-engagements")

urlpatterns = [path("", include(router.urls))]
