# Corporate migration baseline

## PostgreSQL 18 runtime upgrade

The runtime now targets Python 3.14.10, Django 5.2.20, DRF 3.18.3 and PostgreSQL 18.
This runtime change introduces no application model migrations. Dependency apps
may have pending migrations; review the plan with the newly installed packages.
The Redis Python client is 8.2.0; the Compose Redis server remains on 7.4.

PostgreSQL 18's official image stores data in `/var/lib/postgresql/18/docker`
and requires the volume mount at `/var/lib/postgresql`, as documented in the
[official image instructions](https://hub.docker.com/_/postgres#pgdata).
Both Compose files use a new `postgres18_data` volume. The old `postgres_data`
volume is retained for recovery and is not attached to PostgreSQL 18. Changing
the image or moving PostgreSQL 16 files does not upgrade a database.

For an existing installation, perform and rehearse this upgrade manually:

1. Keep the previous release's Compose configuration and application image for
   recovery. Stop application writes, including workers and scheduled jobs.
2. Back up the entire application database using `pg_dump --format=custom`,
   including **all tenant schemas and public**, and capture required roles and
   grants separately. Verify the backup by restoring it into a disposable database.
   Preserve media/private media and the old database volume.
3. Start only `db` and `redis` from the updated Compose configuration. Confirm
   that PostgreSQL reports major version 18 and uses the new persistent volume.
   The production initialization script creates an empty application database
   and its configured application role only on first startup.
4. Restore the application backup into the empty database with PostgreSQL 18's
   `pg_restore --exit-on-error`. Recreate required owners/roles first, or explicitly
   remap ownership/grants to the configured application role. Confirm every tenant
   schema and its migration history was restored before starting the application.
5. Using the new application image against the restored database, run `check`,
   review `migrate --plan`, and review shared/tenant migration plans with
   `migrate_schemas --shared --plan` and `migrate_schemas --tenant --plan`.
   Apply reviewed shared and tenant migrations manually before resuming traffic.
6. Verify readiness, tenant login, billing totals, history and tenant isolation,
   then resume writes. Retain the old volume and backup until acceptance.

Deployments that add Django page caching must invalidate affected cached
responses as described in the
[Django release notes](https://docs.djangoproject.com/en/5.2/releases/5.2.20/).
The checked-in middleware does not enable page caching.

For recovery before writes resume, stop the new stack and use the previous
release's image and Compose file with its original volume. Once writes resume,
rollback requires reconciling those writes; the PostgreSQL 18 data directory
cannot be opened by PostgreSQL 16. Never use `docker compose down --volumes`
as an upgrade step.

No existing or production database is upgraded automatically by these changes.

## Application migration history

Catalogue migration 0006 adds HOURS to service delivery units. Apply it with
`python manage.py migrate_schemas --tenant` during rollout. Date defaults apply
to newly created records.

Catalogue and billing migrations 0005 retire catalogue government charges and
billing frequency, and add line-level discounts and a manual-tax indicator to
bills. Back up the database before rollout. Apply
`python manage.py migrate_schemas --tenant` before restarting the updated
backend and releasing the frontend. Catalogue history retains the old values
in its historical table. Outstanding drafts and issued bills preserve their
existing amounts. Existing engagements are not rebilled.

Billing migration `0004_retire_company_discounts` removes the management permission and its role grants.
Run `python manage.py migrate_schemas --tenant` on rollout. The retired rule and history tables are retained for archival access. Issued bill snapshots and payments are preserved. The migration does not recreate retired grants on rollback.

Catalogue migration `0004` makes the service category optional. Apply it with
`python manage.py migrate_schemas --tenant` before releasing the updated service form.
Existing category assignments and historical records are preserved.

Run `python manage.py migrate_schemas --tenant` for billing 0003 and engagements
0004 during rollout. Existing bills remain issued and existing engagements keep
their historical data. Automatic billing starts with newly created engagements.

Engagements migration 0003 adds nullable board positions and their history.
Run `python manage.py migrate_schemas --tenant` before deploying the updated
board. Existing cards use start date and ID order until reordered.

For company categories, run `python manage.py migrate_schemas --tenant` during
backend rollout. CRM migrations 0006 and 0007 add the nullable category field,
its audit history, four permissions and ten industry defaults. Existing companies
remain uncategorized. Existing workspaces with an account receive the defaults
in the data migration. New workspaces receive them at first-account provisioning.
Existing custom roles keep their grants. Workspace admins can grant category permissions
through User Management.

This port adds CRM, catalogue, engagements and communications as tenant apps.
Each has an initial model/relationship migration pair. CRM additionally seeds
77 Nepal districts with the IDs used in the Java seed. User migration 0002
adds corporate permission categories and capabilities by stable codename.
Existing roles receive no corporate privileges automatically.

CRM migration `0004_advance_district_sequence` advances the tenant's district
ID sequence if needed. The original 77 districts were seeded with explicit IDs.
Apply this migration with `python manage.py migrate_schemas --tenant` so new
districts can receive an available ID. It does not modify any district rows.

CRM migration `0005_company_tax_identifiers` indexes existing PAN and VAT values by company in each tenant. If a number belongs to multiple companies, the migration stops and lists the tenant and conflicting company IDs. Review those records with the data owner, correct the source fields, and rerun `python manage.py migrate_schemas --tenant`. The migration does not rewrite company records.

Core migration `0001_initial` adds a singleton organization profile and its
history; `0002_organization_permissions` seeds view/add/update organization
capabilities under Core Setup. User migration `0003` adds case-insensitive role
uniqueness and permission-membership history. The permission catalogue remains
fixed; custom roles and their selected permission memberships are managed by APIs.
No organization-specific contact data is seeded into tenants.

Billing migration `0001_initial` creates tenant-local bills, line items, payments,
company discounts and their history. Migration `0002_billing_permissions` adds
four assignable capabilities by codename. Apply
`python manage.py migrate_schemas --tenant` to existing BCMS tenant schemas as part of rollout. Each tenant starts
with an empty billing ledger. Importing historical Java invoices is a separate operation.

Catalogue migration `0003` adds nullable unique `seed_key` identifiers to services,
categories and their historical counterparts. Existing records and prices are
unchanged. These keys let fixture reloads recognize records after a tenant renames
or archives them. Default catalogue data is loaded during provisioning, rather
than as a migration that changes every existing tenant.

The old user migration files were removed from this copied repository before
implementation. A new `user/0001_initial.py` was generated because all audited
corporate models depend on that app. This is a fresh-schema BCMS baseline;
no previously released migration was edited. The unreleased generated migrations
were formatted and their graph checked together before handoff.

## Fresh database

Review `python manage.py migrate --plan`, apply shared migrations using
`python manage.py migrate_schemas --shared`, then provision a workspace with
`register_tenant`. The command migrates its schema and seeds the initial
superuser, account fixtures and system role. Corporate capabilities are seeded
by migrations. Create/grant staff roles using the account administration APIs.
The first account triggers the default service fixtures; `register_tenant` also
retries missing defaults explicitly. See [catalogue-provisioning.md](catalogue-provisioning.md).

## Existing databases and Java data

User migration `0004_require_setup_for_unused_accounts` marks existing accounts
that have never signed in for first-login password setup. It skips accounts that
already chose a password through recovery. Apply it with
`python manage.py migrate_schemas --tenant` during the backend rollout.

Do not run this new baseline blindly on an existing SPAS/IMS schema or fake its
migrations. Its migration history and old tables may differ. An upgrade requires
an inventory of applied migrations, a restorable backup, an explicit migration
bridge or an export/import into a fresh BCMS schema, and rehearsal on a copy.
No existing-database upgrade or Java data import is supplied by this implementation.
Java and Python use separate databases and different endpoint contracts.

For a BCMS database already initialized with this port, review the new migration
plan and check role names/codes for case-insensitive duplicates before adding the
role constraints. Role codes remain stable after creation. Membership history
starts recording new changes; it does not reconstruct older permission edits.

No production migrations were applied. QA used a disposable PostgreSQL 16
database with fresh shared and tenant schemas. District and permission data
migrations deliberately have no destructive reverse operation.
