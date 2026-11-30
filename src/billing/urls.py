from rest_framework.routers import SimpleRouter

from .views import BillViewSet, DiscountViewSet

router = SimpleRouter(trailing_slash=False)
router.register("bills", BillViewSet, basename="billing-bills")
router.register("discounts", DiscountViewSet, basename="billing-discounts")
urlpatterns = router.urls
