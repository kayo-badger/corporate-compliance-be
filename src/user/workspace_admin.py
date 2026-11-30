from django.apps import apps as global_apps
from django.db import connection, transaction
from django_tenants.utils import get_public_schema_name

from src.user.constants import WORKSPACE_ADMIN_ROLE
from src.user.models import Permission, UserRole


def refresh_admin_permissions(sender, using, apps=global_apps, **kwargs):
    """Pick up fixed capabilities introduced by future tenant data migrations."""
    if connection.alias != using or connection.schema_name == get_public_schema_name():
        return
    try:
        apps.get_model("user", "HistoricalUserRole_permissions")
    except LookupError:
        # The role tables may not exist after a partial migration or rollback.
        return
    with transaction.atomic():
        role = (
            UserRole.objects.select_for_update()
            .filter(codename=WORKSPACE_ADMIN_ROLE, is_system_managed=True)
            .first()
        )
        if role:
            role._change_reason = "Refresh workspace permission catalogue"
            role.permissions.set(Permission.objects.all())
