from django.core.management.base import BaseCommand, CommandError
from django_tenants.utils import get_public_schema_name, schema_context

from src.user.default_roles import seed_default_roles
from src.user.models import User
from tenants.models import Tenant


class Command(BaseCommand):
    help = "Add missing default roles to an existing tenant, preserving its role settings."

    def add_arguments(self, parser):
        parser.add_argument("schema_name")

    def handle(self, *args, **options):
        schema = options["schema_name"]
        if (
            schema == get_public_schema_name()
            or not Tenant.objects.filter(schema_name=schema).exists()
        ):
            raise CommandError("Choose an existing tenant schema.")
        with schema_context(schema):
            actor = (
                User.objects.filter(is_archived=False)
                .order_by("-is_active", "-is_superuser", "pk")
                .first()
            )
            if actor is None:
                raise CommandError(
                    "Roles will be provisioned when the first tenant user is created."
                )
            created = seed_default_roles(actor)
        self.stdout.write(self.style.SUCCESS(f"{schema}: added {created} default roles."))
