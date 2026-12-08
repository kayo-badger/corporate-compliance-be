# BCMS — Corporate Compliance Backend

Django/DRF backend for Business Compliance Management System (BCMS).
The first corporate modules are implemented with native REST APIs.

## Implemented modules

- **Core** (`src/core`): editable organization details, one profile per workspace.
- **CRM** (`src/crm`): clients, companies, full company profiles, locations,
  licences, stakeholders, notes and the 77 Nepal districts.
- **Catalogue** (`src/catalog`): service categories, firm fees, duration estimates,
  archive/restore and ordering. New tenant
  workspaces automatically receive the default 10 categories and 44 services
  when their first account is created.
- **Engagements** (`src/engagements`): multi-service engagements with one board card,
  assigned staff, priority, status and a linked itemized bill.
- **Communications** (`src/communications`): service enquiries, assigned staff,
  enquiry status, client interactions and follow-up dates.
- **Billing** (`src/billing`) issues NPR bills with quantities, per-service discounts and
  manually entered estimated tax. It records payments and preserves printable invoices.
- **Foundation**: hostname-selected PostgreSQL tenant schemas, JWT accounts,
  dynamic roles with permissions selected from the fixed catalogue, attributed
  history and audit APIs, platform provisioning.

A tenant is a workspace; its business clients and companies are separate records
inside that workspace. The copied multi-tenant infrastructure is retained.
Provision new workspaces with the `register_tenant` management command.

Java data import, compliance tasks, documents and reminders
are future work. These Python endpoints do not use the Java `*-app/get` routes.

## API contract

See [docs/corporate-api.md](docs/corporate-api.md) for routes, fields, permissions,
validation and examples. A runnable HTTP workflow is in
[postman/collections/corporate](postman/collections/corporate).
Organization settings and custom roles are documented in
[docs/organization-and-roles-api.md](docs/organization-and-roles-api.md), with their
own [HTTP workflow](postman/collections/core-and-roles).

Base URL: `http://demo.localhost:8000/api/v1/internal`

- `/crm/clients`, `/crm/companies`, `/crm/companies/{id}/profile`
- `/crm/company-locations`, `/crm/company-licences`, `/crm/company-stakeholders`, `/crm/company-notes`
- `/crm/districts`, `/catalog/categories`, `/catalog/services`
- `/engagements/`, `/communications/enquiries`, `/communications/interactions`
- `/core/organization-details`, `/user-mod/roles`, `/user-mod/permissions`

JSON uses camelCase. Standard resources support GET, POST, PATCH and soft DELETE.
Debug Swagger UI is at `/api/docs/` after signing in, with `/api/schema/` for OpenAPI.

## Local setup

Use Python 3.14.10, PostgreSQL 18 and Redis 7.4. The Python Redis client is
pinned to `redis==8.2.0`; Django is `5.2.20` and DRF is `3.18.3`.
Select Python 3.14.10 with your version manager (`.python-version` is checked in)
and create a new environment when upgrading an existing checkout.

```bash
python3.14 -m venv venv
source venv/bin/activate
python --version  # Must report 3.14.10.
pip install -r requirements/dev.txt
cp .env.example .env
createdb corporate_compliance
```

Set database credentials, Redis settings, `PRIMARY_DOMAIN_SUFFIX=localhost`,
`DEBUG=True` and your own `SECRET_KEY` in `.env`.
For a **fresh database**:

```bash
python manage.py migrate_schemas --shared
python manage.py bootstrap_platform --name "BCMS Platform" --domain localhost
python manage.py create_platform_user platform-admin admin@123 --is_platform_admin
python manage.py register_tenant demo "Demo Corporate Workspace" \
  --domain demo.localhost --admin-username admin \
  --admin-email admin@demo.localhost --admin-password '<tenant-password>'
python manage.py runserver 0.0.0.0:8000
```

Use your own passwords. Provisioning creates the capability catalogue and tenant
superuser; create staff roles and grant the required corporate capabilities explicitly.
The `register_tenant` command also ensures default services are loaded. To fill
missing defaults in another existing workspace, use `python manage.py seed_catalog demo`.
Reloads preserve local edits and archives. See [catalogue provisioning](docs/catalogue-provisioning.md)
for the fixtures, lifecycle hooks and import decisions.
The platform dashboard is at `http://localhost:8000/dashboard`, and tenant admin
at `http://demo.localhost:8000/cms/`.

**Existing databases:** this copy had its old account migrations removed before
this port. The regenerated account baseline is for fresh BCMS schemas; it is
not an automatic upgrade for an existing SPAS/IMS database. Read
[docs/migrations.md](docs/migrations.md) before migrating existing data.

## Verification and deployment

```bash
venv/bin/python manage.py check
venv/bin/python manage.py makemigrations --check --dry-run
venv/bin/python manage.py migrate --plan
venv/bin/ruff check .
venv/bin/python -m pytest -q
```

Run database checks on a local or disposable PostgreSQL database. See
[docs/qa-production-readiness.md](docs/qa-production-readiness.md) for verification
scope and [AGENTS.md](AGENTS.md) for engineering conventions.
Build the production image with `docker build --target production -t bcms-backend:release .`.
Configure `.env.production` from `.env.production.example` with the same image tag,
your domains and credentials. PostgreSQL 18 uses the new `postgres18_data` volume,
mounted at `/var/lib/postgresql`. Existing PostgreSQL 16 installations must follow
the [database upgrade procedure](docs/migrations.md#postgresql-18-runtime-upgrade)
before starting the upgraded application; the new volume starts empty.
For a fresh environment, start the database and cache,
then initialize Django before starting the proxy:

```bash
docker compose --env-file .env.production -f compose.production.yaml up -d db redis
docker compose --env-file .env.production -f compose.production.yaml run --rm web python manage.py migrate_schemas --shared
docker compose --env-file .env.production -f compose.production.yaml run --rm web python manage.py bootstrap_platform --domain api.example.com
docker compose --env-file .env.production -f compose.production.yaml run --rm web python manage.py collectstatic --noinput
docker compose --env-file .env.production -f compose.production.yaml up -d
```

Use the platform account and tenant provisioning commands above with your production
domains. Point the React build at the public Django API root. Keep the Java database
available until any required historical records have been imported and reconciled.
