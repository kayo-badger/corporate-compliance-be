from django.db import migrations


def seed_permissions(apps, schema_editor):
    alias = schema_editor.connection.alias
    module = apps.get_model("user", "MainModule")
    category = apps.get_model("user", "PermissionCategory")
    permission = apps.get_model("user", "Permission")
    core, _ = module.objects.using(alias).get_or_create(
        codename="CORE-SETUP", defaults={"name": "Core Setup"}
    )
    group, _ = category.objects.using(alias).get_or_create(
        codename="ORGANIZATION_DETAILS",
        defaults={"name": "Organization details", "main_module": core},
    )
    for verb in ("view", "add", "update"):
        permission.objects.using(alias).get_or_create(
            codename=f"{verb}_organization_details",
            defaults={"name": f"{verb.title()} organization details", "permission_category": group},
        )


class Migration(migrations.Migration):
    dependencies = [("core", "0001_initial"), ("user", "0002_corporate_permissions")]
    operations = [migrations.RunPython(seed_permissions, migrations.RunPython.noop)]
