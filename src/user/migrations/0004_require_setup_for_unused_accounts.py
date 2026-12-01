from django.db import migrations


def require_setup_for_unused_accounts(apps, schema_editor):
    alias = schema_editor.connection.alias
    users = apps.get_model("user", "User").objects.using(alias)
    completed_recoveries = (
        apps.get_model("user", "UserForgetPasswordRequest")
        .objects.using(alias)
        .filter(consumed_at__isnull=False)
        .values("user_id")
    )
    users.filter(last_login__isnull=True, must_change_password=False).exclude(
        pk__in=completed_recoveries
    ).update(must_change_password=True)


class Migration(migrations.Migration):
    dependencies = [("user", "0003_historicaluserrole_permissions_and_more")]
    operations = [
        migrations.RunPython(require_setup_for_unused_accounts, migrations.RunPython.noop)
    ]
