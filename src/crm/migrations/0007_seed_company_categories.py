import json
from pathlib import Path

from django.db import migrations
from django.utils import timezone


def seed(apps, schema_editor):
    alias = schema_editor.connection.alias
    module = apps.get_model("user", "MainModule").objects.using(alias).get(codename="CORPORATE")
    group, _ = (
        apps.get_model("user", "PermissionCategory")
        .objects.using(alias)
        .get_or_create(
            codename="COMPANY_CATEGORY",
            defaults={"name": "Company categories", "main_module": module},
        )
    )
    permissions = apps.get_model("user", "Permission").objects.using(alias)
    for verb in ("view", "add", "update", "delete"):
        permissions.get_or_create(
            codename=f"{verb}_company_category",
            defaults={"name": f"{verb.title()} Company Categories", "permission_category": group},
        )

    # New schemas receive their audited defaults when the first tenant account is created.
    actor = (
        apps.get_model("user", "User")
        .objects.using(alias)
        .filter(is_archived=False)
        .order_by("-is_active", "-is_superuser", "pk")
        .first()
    )
    if actor is None:
        return
    categories = apps.get_model("crm", "CompanyCategory").objects.using(alias)
    history = apps.get_model("crm", "HistoricalCompanyCategory").objects.using(alias)
    fixture = Path(__file__).resolve().parents[1] / "fixtures" / "company_categories_v1.json"
    for row in json.loads(fixture.read_text()):
        fields = row["fields"]
        category, created = categories.get_or_create(
            seed_key=fields["seed_key"],
            defaults={"name": fields["name"], "created_by_id": actor.pk},
        )
        if created:
            snapshot = {f.attname: getattr(category, f.attname) for f in category._meta.fields}
            history.create(
                **snapshot, history_user_id=actor.pk, history_type="+", history_date=timezone.now()
            )


class Migration(migrations.Migration):
    dependencies = [("crm", "0006_company_category"), ("user", "0002_corporate_permissions")]
    operations = [migrations.RunPython(seed, migrations.RunPython.noop)]
