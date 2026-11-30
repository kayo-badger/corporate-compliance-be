from django.db import connection, transaction
from django.db.models import Exists, OuterRef
from django_tenants.utils import get_public_schema_name

from control_plane.models import PlatformUser
from src.libs.corporate import Conflict
from src.user.constants import WORKSPACE_ADMIN_ROLE
from src.user.models import Permission, User, UserRole
from tenants.models import Tenant


def with_workspace_admin(queryset):
    membership = UserRole.objects.filter(
        users=OuterRef("pk"), codename=WORKSPACE_ADMIN_ROLE, is_system_managed=True
    )
    return queryset.annotate(workspace_admin=Exists(membership))


def stamp_platform_change(record, actor):
    if actor is not None:
        # Platform and tenant identities use separate tables.
        record._history_user = None
        record._change_reason = f"Platform administrator #{actor.pk}"


@transaction.atomic
def set_workspace_admin(user: User, enabled: bool, actor: PlatformUser | None) -> None:
    schema_name = getattr(connection, "schema_name", get_public_schema_name())
    if schema_name == get_public_schema_name():
        raise ValueError("A workspace administrator belongs to a tenant.")
    # Serialize first-time creation of the tenant's protected role.
    Tenant.objects.select_for_update().get(schema_name=schema_name)
    role = (
        UserRole.objects.select_for_update().filter(codename__iexact=WORKSPACE_ADMIN_ROLE).first()
    )
    stamp_platform_change(user, actor)
    if enabled:
        if role and not role.is_system_managed:
            raise Conflict("A custom role already uses the reserved Workspace Admin code.")
        if not role:
            name = "Workspace Admin"
            # Never adopt an existing custom role or change its members' access.
            suffix = 1
            while UserRole.objects.filter(name__iexact=name).exists():
                suffix += 1
                name = f"Workspace Admin ({suffix})"
            role = UserRole(
                name=name, codename=WORKSPACE_ADMIN_ROLE, is_system_managed=True, created_by=user
            )
            stamp_platform_change(role, actor)
            role.save()
        stamp_platform_change(role, actor)
        role.permissions.set(Permission.objects.all())
        if not user.roles.filter(pk=role.pk).exists():
            user.roles.add(role)
    elif role and role.is_system_managed and user.roles.filter(pk=role.pk).exists():
        user.roles.remove(role)
    user.workspace_admin = enabled


@transaction.atomic
def save_tenant_user(
    user: User, actor: PlatformUser | None, *, workspace_admin: bool | None = None
) -> None:
    stamp_platform_change(user, actor)
    user.save()
    if workspace_admin is not None:
        set_workspace_admin(user, workspace_admin and user.is_staff, actor)
