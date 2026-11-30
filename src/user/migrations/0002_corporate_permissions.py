"""Seed capabilities by codename, preserving existing role assignments."""

from django.db import migrations

BASE_PERMISSIONS = [
    ("view_user", "View User", 1),
    ("add_user", "Add User", 1),
    ("edit_user", "Edit User", 1),
    ("delete_user", "Delete User", 1),
    ("view_user_role", "View User Role", 2),
    ("add_user_role", "Add User Role", 2),
    ("edit_user_role", "Edit User Role", 2),
    ("delete_user_role", "Delete User Role", 2),
]
RESOURCES = [
    ("client", "Clients"),
    ("company", "Companies"),
    ("company_location", "Company locations"),
    ("company_licence", "Company licences"),
    ("company_stakeholder", "Company stakeholders"),
    ("company_note", "Company notes"),
    ("service_category", "Service categories"),
    ("service", "Services"),
    ("company_service", "Engagements"),
    ("enquiry_log", "Enquiries"),
    ("log_interaction", "Interactions"),
]


def seed_permissions(apps, schema_editor):
    alias = schema_editor.connection.alias
    module = apps.get_model("user", "MainModule")
    category = apps.get_model("user", "PermissionCategory")
    permission = apps.get_model("user", "Permission")
    core, _ = module.objects.using(alias).get_or_create(
        codename="CORE-SETUP", defaults={"name": "Core Setup"}
    )
    base_categories = {}
    for old_id, code, name in [
        (1, "USER_MANAGEMENT", "User Management"),
        (2, "USER_ROLE_MANAGEMENT", "User Role Management"),
    ]:
        base_categories[old_id], _ = category.objects.using(alias).get_or_create(
            codename=code, defaults={"name": name, "main_module": core}
        )
    for code, name, old_category in BASE_PERMISSIONS:
        permission.objects.using(alias).get_or_create(
            codename=code,
            defaults={"name": name, "permission_category": base_categories[old_category]},
        )
    corporate, _ = module.objects.using(alias).get_or_create(
        codename="CORPORATE", defaults={"name": "Corporate Compliance"}
    )
    for resource, label in RESOURCES:
        group, _ = category.objects.using(alias).get_or_create(
            codename=resource.upper(), defaults={"name": label, "main_module": corporate}
        )
        for verb in ("view", "add", "update", "delete"):
            permission.objects.using(alias).get_or_create(
                codename=f"{verb}_{resource}",
                defaults={"name": f"{verb.title()} {label}", "permission_category": group},
            )
    group, _ = category.objects.using(alias).get_or_create(
        codename="DISTRICTS", defaults={"name": "Districts", "main_module": corporate}
    )
    permission.objects.using(alias).get_or_create(
        codename="view_district", defaults={"name": "View districts", "permission_category": group}
    )


class Migration(migrations.Migration):
    dependencies = [
        ("user", "0001_initial"),
        ("crm", "0003_seed_districts"),
        ("catalog", "0002_initial"),
        ("engagements", "0002_initial"),
        ("communications", "0002_initial"),
    ]
    operations = [migrations.RunPython(seed_permissions, migrations.RunPython.noop)]
