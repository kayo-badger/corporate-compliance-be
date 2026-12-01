from django.db import migrations, models
from django.db.models.deletion import CASCADE


# One unique key space covers both columns, including concurrent and bulk writes.
INSTALL = r"""
LOCK TABLE crm_company IN SHARE ROW EXCLUSIVE MODE;

CREATE FUNCTION crm_tax_number_key(text) RETURNS text
LANGUAGE sql IMMUTABLE STRICT AS $$
    SELECT NULLIF(lower(btrim($1, E' \t\r\n\f' || chr(11))), '')
$$;

DO $$
DECLARE
    conflicts text;
BEGIN
    SELECT string_agg(owners::text, ', ' ORDER BY owners) INTO conflicts
    FROM (
        SELECT array_agg(DISTINCT id ORDER BY id) AS owners
        FROM crm_company
        CROSS JOIN LATERAL (VALUES (crm_tax_number_key(pan)), (crm_tax_number_key(vat))) t(number)
        WHERE number IS NOT NULL
        GROUP BY number
        HAVING count(DISTINCT id) > 1
    ) duplicates;
    IF conflicts IS NOT NULL THEN
        RAISE EXCEPTION 'Tenant % has duplicate company PAN/VAT values. Conflicting company IDs: %',
            current_schema(), conflicts
            USING HINT = 'Review the companies and correct the identifiers before retrying.';
    END IF;
END $$;

INSERT INTO crm_companytaxidentifier (company_id, number)
SELECT DISTINCT id, number FROM crm_company
CROSS JOIN LATERAL (VALUES (crm_tax_number_key(pan)), (crm_tax_number_key(vat))) t(number)
WHERE number IS NOT NULL;

CREATE FUNCTION crm_sync_company_tax_numbers() RETURNS trigger
LANGUAGE plpgsql SET search_path FROM CURRENT AS $$
DECLARE
    pan_key text;
    vat_key text;
    keys text[];
    tax_key text;
BEGIN
    IF TG_OP = 'DELETE' THEN
        DELETE FROM crm_companytaxidentifier WHERE company_id = OLD.id;
        RETURN OLD;
    END IF;
    IF TG_OP = 'UPDATE' AND NEW.pan IS NOT DISTINCT FROM OLD.pan
                        AND NEW.vat IS NOT DISTINCT FROM OLD.vat THEN
        RETURN NEW;
    END IF;

    pan_key := crm_tax_number_key(NEW.pan);
    vat_key := crm_tax_number_key(NEW.vat);
    keys := array_remove(ARRAY[pan_key, vat_key], NULL);
    DELETE FROM crm_companytaxidentifier WHERE company_id = NEW.id AND NOT (number = ANY(keys));

    FOR tax_key IN SELECT DISTINCT unnest(keys) ORDER BY 1 LOOP
        INSERT INTO crm_companytaxidentifier (number, company_id) VALUES (tax_key, NEW.id)
        ON CONFLICT (number) DO NOTHING;
        IF NOT FOUND AND NOT EXISTS (
            SELECT 1 FROM crm_companytaxidentifier WHERE number = tax_key AND company_id = NEW.id
        ) THEN
            RAISE unique_violation USING MESSAGE = 'Another company owns this tax number.',
                CONSTRAINT = CASE WHEN tax_key = pan_key THEN 'crm_company_pan_taken'
                                  ELSE 'crm_company_vat_taken' END;
        END IF;
    END LOOP;
    RETURN NEW;
END $$;

CREATE TRIGGER crm_company_tax_numbers
AFTER INSERT OR UPDATE OF pan, vat OR DELETE ON crm_company
FOR EACH ROW EXECUTE FUNCTION crm_sync_company_tax_numbers();
"""

UNINSTALL = """
DROP TRIGGER crm_company_tax_numbers ON crm_company;
DROP FUNCTION crm_sync_company_tax_numbers();
DROP FUNCTION crm_tax_number_key(text);
"""


class Migration(migrations.Migration):
    dependencies = [("crm", "0004_advance_district_sequence")]

    operations = [
        migrations.CreateModel(
            name="CompanyTaxIdentifier",
            fields=[
                ("number", models.CharField(max_length=30, primary_key=True, serialize=False)),
                ("company", models.ForeignKey(on_delete=CASCADE, related_name="+", to="crm.company")),
            ],
        ),
        migrations.RunSQL(INSTALL, UNINSTALL),
    ]
