from pathlib import Path
from typing import TYPE_CHECKING, cast

from django.core import serializers
from django.db import connection, transaction
from django.db.models import Q
from django.db.models.signals import post_save
from django.dispatch import receiver
from django_tenants.utils import get_public_schema_name

from src.user.models import User, UserRole
from tenants.models import Tenant

if TYPE_CHECKING:
    from django_tenants.postgresql_backend.base import DatabaseWrapper

ROLE_FIXTURE = Path(__file__).parent / "fixtures" / "user_role.json"


@transaction.atomic
def seed_default_roles(actor: User) -> int:
    """Create missing roles using this tenant's actor and permission IDs."""
    schema_name = cast("DatabaseWrapper", connection).schema_name
    if schema_name == get_public_schema_name():
        raise ValueError("Choose a tenant workspace to seed roles.")
    Tenant.objects.select_for_update().get(schema_name=schema_name)
    created = 0
    for row in serializers.deserialize("json", ROLE_FIXTURE.read_text()):
        template = cast(UserRole, row.object)
        if UserRole.objects.filter(
            Q(codename__iexact=template.codename) | Q(name__iexact=template.name)
        ).exists():
            continue
        role = UserRole(
            codename=template.codename,
            name=template.name,
            is_system_managed=template.is_system_managed,
            created_by=actor,
        )
        # These attributes are supplied dynamically by django-simple-history.
        role._history_user = actor  # type: ignore[attr-defined]
        role._change_reason = "Provision default workspace role"  # type: ignore[attr-defined]
        role.save()
        assert row.m2m_data is not None
        role.permissions.set(row.m2m_data["permissions"])
        created += 1
    return created


@receiver(post_save, sender=User, dispatch_uid="user.seed_roles_after_first_account")
def seed_first_account_roles(sender, instance, created, raw, using, **kwargs):
    if (
        not created
        or raw
        or using != connection.alias
        or connection.schema_name == get_public_schema_name()
    ):
        return
    if not User.objects.exclude(pk=instance.pk).exists():
        seed_default_roles(instance)
