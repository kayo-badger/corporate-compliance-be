"""Register a workspace: schema, domain, default catalogue and first admin."""

import json
from pathlib import Path

from django.conf import settings
from django.core.management import call_command
from django.core.management.base import BaseCommand, CommandError
from django_tenants.utils import schema_context

from tenants.models import Domain, Tenant

FIXTURES = ("main_module.json", "permission_category.json", "permissions.json")
ROLE_FIXTURE = Path(settings.BASE_DIR) / "src" / "user" / "fixtures" / "user_role.json"


class Command(BaseCommand):
    help = (
        "Create a tenant with its schema, subdomain, seeded permissions and an "
        "admin account. Safe to re-run: existing pieces are left alone."
    )

    def add_arguments(self, parser):
        parser.add_argument("schema_name", help="Postgres schema, e.g. demo")
        parser.add_argument("name", help='Workspace name, e.g. "Example Compliance"')
        parser.add_argument(
            "--domain",
            help="Host that serves this workspace. Defaults to <schema>.localhost",
        )
        parser.add_argument("--admin-username", default="admin")
        parser.add_argument("--admin-email", default=None)
        parser.add_argument("--admin-password", default="Admin!2345")

    def handle(self, *args, **options):
        schema_name = options["schema_name"].strip().lower()
        name = options["name"].strip()
        domain = (options["domain"] or f"{schema_name}.localhost").strip().lower()

        if schema_name == "public":
            raise CommandError("The public schema is the platform, not a tenant workspace.")

        tenant, created = Tenant.objects.get_or_create(
            schema_name=schema_name,
            defaults={"name": name, "subdomain": schema_name, "is_active": True},
        )
        self._report("schema", schema_name, created)

        if not created and not tenant.is_active:
            tenant.activate()
            self.stdout.write("  reactivated a suspended tenant")

        existing_domain = Domain.objects.filter(domain=domain).first()
        if existing_domain and existing_domain.tenant_id != tenant.id:
            raise CommandError(
                f"{domain} already points at schema "
                f"'{existing_domain.tenant.schema_name}'. Pick another host or "
                f"move that domain first."
            )

        _, domain_created = Domain.objects.get_or_create(
            domain=domain, defaults={"tenant": tenant, "is_primary": True}
        )
        self._report("domain", domain, domain_created)

        # Bring an existing tenant schema up to date before retrying provisioning.
        call_command("migrate_schemas", schema_name=schema_name, verbosity=0)
        self.stdout.write("  migrations applied")

        with schema_context(schema_name):
            self._seed(options)

        self.stdout.write("")
        self.stdout.write(self.style.SUCCESS(f"{name} is ready."))
        self.stdout.write(f"  app  http://{domain}:3000")
        self.stdout.write(f"  api  http://{domain}:8000/api/v1/internal")
        self.stdout.write(f"  cms  http://{domain}:8000/{settings.ADMIN_URL}")
        self.stdout.write(
            f"  sign in as '{options['admin_username']}' / '{options['admin_password']}'"
        )

    def _seed(self, options):
        from src.catalog.bootstrap import seed_default_catalog
        from src.catalog.models import Service
        from src.user.models import User, UserRole

        username = options["admin_username"]
        domain = options["domain"] or f"{options['schema_name']}.localhost"
        email = options["admin_email"] or f"{username}@{domain}"

        admin = User.objects.filter(username=username).first()
        if admin is None:
            admin = User.objects.create_superuser(
                username=username,
                email=email,
                password=options["admin_password"],
                must_change_password=True,
            )
            self._report("admin", username, True)
        else:
            self._report("admin", username, False)

        # A panel-provisioned workspace may already own its Workspace Admin role.
        # Resolve the base role fixture by codename so its old PK cannot overwrite it.
        for row in json.loads(ROLE_FIXTURE.read_text()):
            fields = row["fields"]
            if UserRole.objects.filter(codename=fields["codename"]).exists():
                continue
            call_command("loaddata", *FIXTURES, verbosity=0)
            UserRole.objects.get_or_create(
                codename=fields["codename"],
                defaults={"name": fields["name"], "created_by": admin, "is_system_managed": True},
            )
        self._report("roles", f"{UserRole.objects.count()} present", False)

        # Also repairs a prior interrupted provisioning run after its admin was
        # saved. Existing catalogue edits/archives are preserved on every retry.
        result = seed_default_catalog(actor=admin)
        self._report(
            "catalog",
            f"{Service.objects.filter(seed_key__isnull=False).count()} defaults present ({result.services_created} added)",
            bool(result.services_created),
        )

    def _report(self, label: str, value: str, created: bool):
        mark = self.style.SUCCESS("created") if created else "exists "
        self.stdout.write(f"  {mark}  {label:<7} {value}")
