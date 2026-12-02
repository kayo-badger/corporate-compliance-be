from django.db import migrations


def detach_archive_relations(apps, schema_editor):
    # Keep the original IDs as snapshots. Archived rows must not block changes to live records.
    connection = schema_editor.connection
    quote = schema_editor.quote_name
    for model in ("CompanyDiscount", "HistoricalCompanyDiscount"):
        table = apps.get_model("billing", model)._meta.db_table
        with connection.cursor() as cursor:
            constraints = connection.introspection.get_constraints(cursor, table)
        for name, constraint in constraints.items():
            if constraint["foreign_key"]:
                schema_editor.execute(f"ALTER TABLE {quote(table)} DROP CONSTRAINT {quote(name)}")


def retire_manage_permission(apps, schema_editor):
    permissions = apps.get_model("user", "Permission").objects.using(schema_editor.connection.alias)
    permissions.filter(codename="manage_company_discount").delete()


class Migration(migrations.Migration):
    dependencies = [("billing", "0003_engagement_bills_and_drafts")]
    operations = [
        migrations.RunPython(detach_archive_relations),
        # Retain the retired tables as an archive, including the original audit records.
        migrations.SeparateDatabaseAndState(
            state_operations=[
                migrations.DeleteModel(name="CompanyDiscount"),
                migrations.DeleteModel(name="HistoricalCompanyDiscount"),
            ],
        ),
        migrations.RunPython(retire_manage_permission),
    ]
