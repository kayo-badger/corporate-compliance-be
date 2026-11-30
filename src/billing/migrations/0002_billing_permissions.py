from django.db import migrations


def seed_permissions(apps, schema_editor):
    alias = schema_editor.connection.alias
    module = apps.get_model("user", "MainModule").objects.using(alias).get(codename="CORPORATE")
    group, _ = apps.get_model("user", "PermissionCategory").objects.using(alias).get_or_create(
        codename="BILLING", defaults={"name": "Billing", "main_module": module}
    )
    permissions = apps.get_model("user", "Permission").objects.using(alias)
    for code, label in {
        "view_company_bill": "View bills",
        "add_company_bill": "Issue bills",
        "update_company_bill": "Record payments and void bills",
        "manage_company_discount": "Manage company discounts",
    }.items():
        permissions.get_or_create(codename=code, defaults={"name": label, "permission_category": group})


class Migration(migrations.Migration):
    dependencies = [("billing", "0001_initial"), ("user", "0002_corporate_permissions")]
    operations = [migrations.RunPython(seed_permissions, migrations.RunPython.noop)]
