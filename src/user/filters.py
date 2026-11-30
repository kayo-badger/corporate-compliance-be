from src.libs.corporate_filters import RecordFilter

from .models import UserRole


class UserRoleFilter(RecordFilter):
    class Meta:
        model = UserRole
        fields = ("is_active",)
