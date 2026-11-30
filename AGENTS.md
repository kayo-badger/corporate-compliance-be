# BCMS Backend Engineering Guide

## Scope and modules

This repository is the BCMS Django backend. Keep frontend work in its repository.
A tenant is an organization/workspace isolated in a PostgreSQL schema; a client
is a business contact inside that schema, and a company belongs to a client.

- `src/crm`: clients, companies, locations, licences, stakeholders, notes, districts.
- `src/catalog`: categories and services; `src/engagements`: company service work.
- `src/communications`: enquiries and client interactions.
- `src/core`: singleton workspace organization details; custom roles stay in `src/user`.
- `src/user`, `src/audit`, `tenants`, `control_plane`: accounts, history, platform.
- `src/billing` handles bills, payments and company discounts. Documents and compliance workflows are future work.

## Authorization and integrity

- Use `CorporatePermission`/`ModelPermission` for capabilities and tenant scoping.
- Corporate capabilities apply tenant-wide; assigned staff/owners are workflow metadata.
- Never trust client-supplied tenant, actor or relation IDs. Validate write references
  in the current schema, including POST/bulk requests; guessed foreign IDs must fail.
- Superuser bypass applies only inside the current tenant. Legacy student accounts
  cannot access staff APIs. Temporary-password accounts must finish password setup.
- Company profile sections must honor their related resource's view permission.
- Put universal invariants in models, mirror them in serializers, and use database
  constraints for uniqueness, numeric ranges and conditional live-row invariants.
- Use PROTECT relations, soft archive and attributed simple-history snapshots.
- Preserve created_by; stamp updated_by on edits, archives and bulk changes.
- Make multi-row writes atomic, lock shared parents consistently, and preserve history.
- Avoid queryset update() for audited changes; use select/prefetch_related for reads.

## API and migrations

Follow [docs/api-design.md](docs/api-design.md) and [docs/corporate-api.md](docs/corporate-api.md).
Use native REST routes under `/api/v1/internal/`, camelCase JSON and snake_case Python.
Lists use count/next/previous/results; limit=0 returns all authorized rows.
Use 400 field errors, 401 authentication, 403 permissions, 404 scoped misses and 409 conflicts.
Keep fixtures stable by codename and data migrations based on historical models.
Never edit released migrations. Document corrections to an unreleased migration graph.
Read [docs/migrations.md](docs/migrations.md) before any existing-database upgrade.
Do not apply production migrations automatically; preserve unrelated working-tree changes.

## Verification and handoff

Use PostgreSQL; do not weaken schema constraints to avoid database testing.
Run `venv/bin/python manage.py makemigrations --check --dry-run`, `migrate --plan`,
`check`, `venv/bin/ruff check .`, and `venv/bin/python -m pytest -q` before handoff.
Test positive/negative capabilities, cross-tenant reads/writes, lifecycle, effective
PATCH validation, database constraints and actor attribution. Update the API contract,
collection and [docs/qa-production-readiness.md](docs/qa-production-readiness.md) when behavior changes.
Report checks, migrations and material limitations; keep Java/frontend untouched unless requested.
