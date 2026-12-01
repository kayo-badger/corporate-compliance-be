from django.core.management.base import BaseCommand, CommandError
from django_tenants.utils import get_public_schema_name, schema_context

from src.catalog.bootstrap import seed_default_catalog
from tenants.models import Tenant


class Command(BaseCommand):
    help = (
        "Fill missing default company categories, service categories and services in one tenant."
    )

    def add_arguments(self, parser):
        parser.add_argument("schema_name")

    def handle(self, *args, **options):
        schema = options["schema_name"]
        if (
            schema == get_public_schema_name()
            or not Tenant.objects.filter(schema_name=schema).exists()
        ):
            raise CommandError("Choose an existing tenant schema, not the public platform.")
        with schema_context(schema):
            result = seed_default_catalog()
        if result is None:
            raise CommandError(
                "Create the tenant's first account before loading audited catalogue records."
            )
        self.stdout.write(
            self.style.SUCCESS(
                f"{schema}: created {result.company_categories_created} company categories, "
                f"{result.categories_created} service categories and {result.services_created} services; "
                f"adopted {result.records_adopted} existing records; skipped {result.services_skipped} services under archived categories."
            )
        )
