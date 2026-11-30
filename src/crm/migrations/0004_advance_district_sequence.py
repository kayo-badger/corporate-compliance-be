from django.db import migrations


class Migration(migrations.Migration):
    dependencies = [("crm", "0003_seed_districts")]

    # 0003 inserted explicit IDs. Advance the tenant's sequence before its next
    # district insert, keeping higher sequence values from earlier edits.
    operations = [
        migrations.RunSQL(
            [
                "LOCK TABLE crm_district IN SHARE ROW EXCLUSIVE MODE",
                """
                WITH district_ids AS (
                    SELECT MAX(id) AS highest_id,
                           pg_get_serial_sequence('crm_district', 'id')::regclass AS sequence_id
                    FROM crm_district
                )
                SELECT setval(sequence_id, highest_id)
                FROM district_ids
                WHERE COALESCE(pg_sequence_last_value(sequence_id), 0) < highest_id
                """,
            ],
            reverse_sql=migrations.RunSQL.noop,
        ),
    ]
