from typing import Any, ClassVar, TypeGuard

from django.db.models import Q
from rest_framework.permissions import SAFE_METHODS, BasePermission

from src.user.constants import ADMIN_ONLY_PERMISSIONS, WORKSPACE_ADMIN_ROLE
from src.user.models import Permission, User


def is_student_account(user: Any) -> bool:
    """Linked student identity survives role removal and takes precedence over staff flags."""
    return bool(
        user
        and user.is_authenticated
        and (hasattr(user, "student_profile") or user.roles.filter(codename="STUDENT").exists())
    )


def is_staff_account(user: Any) -> TypeGuard[User]:
    """Staff features require an active staff identity with a private password."""
    return bool(
        user
        and user.is_authenticated
        and user.is_active
        and not user.is_archived
        and not user.must_change_password
        and not is_student_account(user)
    )


def is_workspace_admin(user: User) -> bool:
    return (
        user.is_superuser
        or user.roles.filter(
            codename=WORKSPACE_ADMIN_ROLE, is_system_managed=True, is_active=True, is_archived=False
        ).exists()
    )


def get_permissions_for_user(user: User | None) -> list[str]:
    """
    Every permission codename the user may act on.

    A superuser holds all of them, which is what the frontend needs in order to
    render the full menu without special-casing.
    """
    if not is_staff_account(user):
        return []

    queryset = Permission.objects.filter(is_active=True)

    if not is_workspace_admin(user):
        roles = user.roles.filter(is_active=True, is_archived=False)
        queryset = queryset.filter(userrole__in=roles).exclude(codename__in=ADMIN_ONLY_PERMISSIONS)
        # Only a deliberately assigned custom role may grant organization writes.
        organization_writes = ("add_organization_details", "update_organization_details")
        explicit = Permission.objects.filter(
            codename__in=organization_writes, userrole__in=roles.filter(is_system_managed=False)
        )
        queryset = queryset.filter(
            ~Q(codename__in=organization_writes) | Q(pk__in=explicit.values("pk"))
        )

    return sorted(set(queryset.values_list("codename", flat=True)))


def get_role_permissions(request: Any) -> list[str]:
    return get_permissions_for_user(getattr(request, "user", None))


def validate_permissions(request: Any, user_permissions_dict: dict[str, object]) -> bool:
    if not is_staff_account(request.user):
        return False

    if request.user.is_superuser:
        return True

    role_permissions = get_role_permissions(request)

    method = request.method
    if method in SAFE_METHODS:
        method = "SAFE_METHODS"

    method_permission = user_permissions_dict.get(method)
    return bool(method_permission and method_permission in role_permissions)


class ModelPermission(BasePermission):
    """
    Base for resource permissions.

    Subclasses set `permission_map`, keyed by HTTP method with "SAFE_METHODS"
    standing in for every read. One codename per operation, so a role grants
    exactly the API calls it should.
    """

    permission_map: ClassVar[dict[str, object]] = {}

    def has_permission(self, request: Any, view: Any) -> bool:
        return validate_permissions(request, self.permission_map)
