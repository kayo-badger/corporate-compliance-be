# Default service catalogue and tenant provisioning

The same tenant bootstrap loads ten industry categories from
`src/crm/fixtures/company_categories_v1.json`. They belong to the CRM company
catalogue. Repeating `seed_catalog <schema_name>` preserves category edits and deletions.

New workspaces receive 10 service categories and 44 services from the supplied
`bcms_services (1).json`, converted into Django JSON fixtures:

- `src/catalog/fixtures/default_service_categories.json`
- `src/catalog/fixtures/default_services.json`

The defaults become tenant-owned editable records. They are not shared across
schemas and are not tied to CRM client/company creation.

## New workspace lifecycle

Use the renamed command:

```bash
python manage.py register_tenant demo "Demo Corporate Workspace" \
  --domain demo.localhost --admin-username admin \
  --admin-email admin@demo.localhost --admin-password '<tenant-password>'
```

The former `register_college` command has been removed; update scripts to use
`register_tenant`. Its schema/name/domain/admin options are otherwise preserved.
New default admin email addresses use the workspace hostname, not an academic domain.

`CatalogConfig.ready()` registers two lifecycle receivers:

1. `post_schema_sync` runs only after a tenant schema is migrated. It seeds when
   an account already exists, and otherwise waits without fabricating a user.
2. The first real, nonarchived tenant account's `post_save` seeds the catalogue
   with that account as `created_by` and history actor. Additional account creation
   does not reload or change the catalogue in an existing workspace.

This covers command provisioning, platform tenant/account creation and normal
model/manager creation. Tenant creation alone has no audit actor, so the catalogue
remains empty until its first account is provisioned. Public schemas and raw
fixture user saves are skipped. `register_tenant` also calls the idempotent loader
after account/role setup to repair a previously interrupted run.

Supported account provisioning paths wrap account creation and its automatic
catalogue load in a transaction. A fixture failure raises and rolls back the
batch; it does not quietly leave a partially loaded catalogue.
`CATALOG_AUTO_SEED=True` is the default. Existing API tests disable it only to
keep their focused hand-built data; dedicated provisioning tests exercise the
actual signals with automatic seeding enabled.

## Safe manual loading and retries

```bash
python manage.py seed_catalog demo
```

Use this for an existing tenant or a retry after restoring/fixing setup. The
command requires an existing nonpublic schema and at least one nonarchived user.
It picks the first active administrator where available, otherwise the first
available account, as actor for new records. It reports created/adopted/skipped counts.
It does not migrate schemas; apply the reviewed migration plan first.

Use `seed_catalog` instead of raw `loaddata` for these audited fixtures. Fixture
PKs represent file-local relationships, not destination database IDs. The loader
uses Django deserialization, replaces the actor/category references with real
tenant-local records, validates each model, and saves attributed history.
There is no `created_by=1` assumption or hard-coded destination primary key.

The load is atomic and locks the tenant row to serialize concurrent seed/retry
operations. Stable internal `seed_key` identifiers let it preserve renamed or
moved records, fees, order, active/catalogue status, and soft archives on reload.
Existing case-insensitive matching names are adopted by adding a seed key; their
business fields and original creator are retained. An archived category does not
receive newly created live services. Missing records can be filled without
resetting tenant customizations; a key collision fails rather than overwriting.
Seed keys are not writable through the business APIs.

Existing populated tenants are not backfilled merely by creating another user.
Run `seed_catalog <schema>` explicitly to opt a tenant into missing defaults.
Changing a fixture later affects new/missing records, not already customized rows.

## Import decisions

- The source contained two case-insensitively identical company-registration
  names. At the user's direction, the NPR 15,000 incorporation entry is kept;
  the NPR 1,000 Registration entry is excluded. All 10 categories remain.
- Names, Nepali category labels, descriptions, fees and durations are preserved.
- `Variable` government fees map to `VARIES`. `Free` maps to `FIXED` with a
  known `0.00` amount; `None` maps to `NONE` with no amount.
- Billing labels map to existing enum values, such as `One off` → `ONE_OFF`.
  Hourly pricing retains its null fixed fee; missing optional text becomes empty.
- Decimal fees are stored as strings in fixture JSON to preserve precision.
- Source `options` and `source` metadata are not additional model fields.

The frontend and Java backend are unchanged by this implementation.
