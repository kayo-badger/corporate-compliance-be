from django.urls import include, path
from rest_framework.routers import DefaultRouter

from .views import EnquiryViewSet, InteractionViewSet

router = DefaultRouter(trailing_slash=False)
router.register("enquiries", EnquiryViewSet, basename="communications-enquiries")
router.register("interactions", InteractionViewSet, basename="communications-interactions")

urlpatterns = [path("", include(router.urls))]
