from django.conf import settings
from django.db import connection
from django.db.models.signals import post_save
from django.dispatch import receiver
from django_tenants.signals import post_schema_sync
from django_tenants.utils import get_public_schema_name, schema_context

from src.user.models import User

from .bootstrap import seed_default_catalog


@receiver(post_schema_sync, dispatch_uid="catalog.seed_after_tenant_schema_sync")
def seed_after_tenant_schema_sync(sender, tenant, **kwargs):
    if not settings.CATALOG_AUTO_SEED or tenant.schema_name == get_public_schema_name():
        return
    # Brand-new schemas have no user yet; copied/recreated schemas may have one.
    with schema_context(tenant.schema_name):
        seed_default_catalog()


@receiver(post_save, sender=User, dispatch_uid="catalog.seed_after_first_tenant_account")
def seed_after_first_tenant_account(sender, instance, created, raw, using, **kwargs):
    if (
        not settings.CATALOG_AUTO_SEED
        or not created
        or raw
        or using != connection.alias
        or connection.schema_name == get_public_schema_name()
        or instance.is_archived
    ):
        return
    # Creating another user in an existing workspace is not a catalogue update.
    if not User.objects.exclude(pk=instance.pk).exists():
        seed_default_catalog(actor=instance)
