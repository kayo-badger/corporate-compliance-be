# Corporate backend verification

Initially verified on 2026-11-30 using Python 3.12, Django 5.2 and a disposable
PostgreSQL 16 database. The frontend integration was exercised against a local
tenant. Subsequent runtime verification is recorded below.

## Runtime upgrade verification — 2026-12-08

The project now uses Python 3.14.10, Django 5.2.20, DRF 3.18.3 and
`redis==8.2.0`. PostgreSQL 18 replaces 16 in local/production Compose and CI.
Celery 5.7 with its Redis extra validates the Kombu/Redis dependency combination;
django-redis, psycopg2, drf-spectacular, Gunicorn, Uvicorn and typing tools were
updated alongside it. The tenant backend remains django-tenants 3.10.1.

- The full suite passed from the project's Python 3.14.10 `venv`: **161 tests
  and 20 subtests**, using disposable PostgreSQL 18.7 and Redis 8.4 services.
- Three additional Redis integration checks also passed inside the development
  image against Compose's Redis 7.4.11: cache operations/cached sessions, Celery
  broker message delivery and Redis task-result storage/retrieval. CI enables
  these checks with `REDIS_INTEGRATION_TESTS=1`; ordinary local test runs skip
  them unless that flag is set with a disposable Redis instance.
- Django system checks, migration drift, Ruff lint/format, mypy, `pip check`
  and both Compose configuration validations passed.
- Fresh shared/tenant migration and workspace provisioning passed, including
  role/catalogue seeding. Shared and tenant migration plans have no pending
  operations. No application migrations were added or edited.
- Production and development Docker images built successfully on Linux arm64.
  The production image reports Python 3.14.10 and has no broken requirements.
  Its readiness view successfully connected to PostgreSQL 18 and Redis 7.4.
  Gunicorn's new default control socket is explicitly disabled so it does not
  attempt to create files in the non-root user's absent home directory.
  The rebuilt default Gunicorn command and container health probe passed as
  user `spas` with a read-only root filesystem and writable `/tmp`.
- Docker PostgreSQL reports `/var/lib/postgresql/18/docker` as its data directory
  with the named volume mounted at `/var/lib/postgresql`. A probe row survived
  database-container recreation.
- OpenAPI validation completed with zero errors and the previously recorded
  status-enum naming warning (`Status0efEnum`). API routes and payloads are
  unchanged; the existing HTTP collections remain applicable.

Existing PostgreSQL databases were not upgraded, and no production migrations
were applied. The new `postgres18_data` volume starts empty; follow the manual
[upgrade procedure](migrations.md#postgresql-18-runtime-upgrade) before switching
an existing installation. Image builds were verified on arm64; CI provides the
Linux amd64 build check.

## Supported surface

Catalogue tests cover creating a service without a category, preserving assignments on edit, and clearing them explicitly. Billing tests cover uncategorized services and per-line discounts. Retirement coverage checks that the old rule API returns 404, existing rules are ignored, drafts are repriced on issue and issued bills retain their recorded amounts.

Billing tests cover engagement creation, replay, rollback after a line failure,
draft pricing permissions, issue-time validation and exclusion from receivables.
Multi-service tests verify one card and bill, per-line percentage rounding, fixed
discounts, manual tax, secondary-service filters, duplicate prevention and
completion of a mixed-price draft. On 2026-12-02, Chrome submitted a two-service
engagement at phone width and verified the saved NPR 300.05 bill at desktop
width. A quoted service produced a draft that was priced and issued at NPR 90.
The tenant migration rehearsal preserved existing catalogue fee history and
verified that new history records could be written.

Engagement cards open the linked invoice using the same billing permissions as
the Billing page. Revision tests cover stale updates, payment and void locks,
historical discounts and VAT, cross-bill line IDs, and keeping card services
and filters in sync when a line is removed.

CRM (clients, companies, profile children, district lookup), catalogue, engagements,
enquiries and interactions have native REST APIs. Tenant/account administration,
editable organization settings, dynamic roles, the fixed permission catalogue
and audit/history remain integrated. The frontend uses the corporate APIs and dashboard summary. Billing and payments use the tenant billing API.

The Chrome check exercised staff login and password setup, role creation/assignment,
restricted navigation, organization setup and editing, and record writes from the
React API layer. It also exercised company profile children, catalogue archival and
restoration, pagination, engagements, enquiries and interactions against Django.

The corporate Postman collection creates a WhatsApp interaction using the channel value `Whats App`.

Authentication was exercised on 2026-12-01 in Chrome against the local tenant API.
The checks covered first-login routing after refresh, password changes, recovery by
email code, resend, single-use confirmation, and sign-in with the replacement
password. Django delivered the messages to a local test inbox. The backend suite
also checks expiry of a code and its verified reset session.

Role provisioning tests cover assigning each starter role, allowed and denied API
requests, and rerunning the loader after customization, archival or a name collision.

Engagement tests cover the assigned staff display name, username fallback and clearing an assignment.
Board ordering tests cover moves in both directions, relative order of intervening
cards, invalid anchors, stale columns, attribution and the update permission.

The client list API test checks that assigned staff can be identified by username when their name is blank, and that all name parts reach the list.

Company tax identifier tests cover PAN/VAT collisions on create and edit, matching values on the same company, blank fields, archived owners and database enforcement on bulk updates.

Company archive tests cover companies with bills or engagements, including historical records, and successful archival of an unlinked company.

## Checks completed

Dashboard billing period verification on 2026-12-03:

- The dashboard replaces the four record cards with Today, This Week, This Month,
  This Year and Total; Today is the default. These select one issue-date cohort
  for all four billing cards and the collection rate.
- PostgreSQL regression suite: 158 tests and 20 subtests passed. Billing coverage
  includes exact decimal sums, multiple lines and split payments without duplicate
  totals, inclusive period starts, Kathmandu midnight and year rollover, current
  overdue balances, empty periods, draft/void/archive exclusions, invalid periods,
  permission checks and cross-tenant summary isolation.
- Django system checks, migration drift check, migration plan against the isolated
  test database and Ruff passed; no model changes or pending migrations.
- Frontend production build and ESLint passed. Isolated Chrome checks with API
  fixtures verified all five filters and rates, default and mandatory selection,
  clearing previous-period figures while loading, zero totals, retry after an
  error and desktop/phone layout. PostgreSQL tests verify aggregation separately.
- Corporate Postman collection lint: 52 requests, no errors or warnings. The
  added Today summary request checks that billed, collected and outstanding
  reconcile; this request was linted, not run over live HTTP in this check.
- OpenAPI validation completed with zero errors and one status-enum naming
  collision warning (`Status0efEnum`); strict fail-on-warning validation reports
  that warning. The summary contract exposes all five period choices.

Tenant API regression tests cover name casing on creation and rename, audit
history on an unrelated edit to an imported company, and district uniqueness
after normalization.

- `manage.py check`: no issues.
- `manage.py makemigrations --check --dry-run`: no changes detected.
- `manage.py migrate --plan`: no pending operations in the migrated QA schemas.
- Fresh shared and tenant provisioning succeeded, including district/capability seeding.
- `manage.py spectacular --urlconf config.tenant_urls --validate --fail-on-warn`:
  generated a valid OpenAPI contract without warnings.
- `ruff check .` and `git diff --check`: passed.
- `python -m pytest -q` passed all 121 tests and 3 subtests.
- Chrome verified that creating the first user from the platform panel returns HTTP 201
  and lists the account in the tenant directory. A simulated HTML error response
  produced a short error message in the form.
- Platform account tests cover the default Workspace Admin role, restricted-account opt-out,
  revocation and restoration, dashboard access and catalogue updates. A tenant account
  editor cannot modify a Workspace Admin account. Chrome verified that a newly
  provisioned Workspace Admin with Django superuser disabled could sign in, view
  the dashboard cards and open billing with the Create bill action available.
- The authenticated API regression test covers account creation and editing, records
  the platform administrator's ID in the tenant history, and verifies that the first
  account owns all 44 default services.
- Fresh `register_tenant` provisioning: 10 default categories and 44 services
  loaded automatically; repeated `register_tenant` and `seed_catalog` created
  zero duplicates and preserved the existing catalogue.
- `postman collection lint postman/collections/corporate`: 46 requests, no issues.
- Real local HTTP collection run: **46 requests, 65 assertions, zero failures**, exit 0.
  Executed against the final Django server and a disposable administrative tenant;
  collection results were kept local using `--no-report-events`.
- Organization/role/dashboard collection lint: 23 requests, no errors or warnings.
- Organization/role/dashboard real HTTP run: **23 requests, 35 assertions, zero failures**,
  exit 0, against the disposable tenant with results kept local.

Chrome exercised discount setup, bill preview and issue, the printable issuer, a partial
payment and voiding an unpaid bill. Concurrent HTTP submissions confirmed that
retries create one bill or payment and competing payments cannot overdraw a bill.
Two-schema billing tests exercise tenant JWTs and foreign bill/payment IDs.

Regression coverage includes live/archived relations, tenant JWT and guessed-ID
isolation, positive/negative capabilities, first-login account restrictions,
profile section permissions, field/effective-PATCH validation, fee snapshots,
completion/reopening rules, follow-up and BS-date filters, unique/open-engagement
database constraints, primary-location switching, soft archive guards and actors.
Organization/role coverage additionally verifies singleton constraints, explicit
initialization, partial edits, internal-role protection, fixed catalogue selection,
permission replacement/clearing, deactivation effects on existing JWT sessions,
assignment availability, administrator-only permission grants, tenant boundaries and M2M history.
Default catalogue tests exercise the real schema/account signals, first-account
rollback on seed failure, remapped fixture IDs, actor attribution, supplied fee
mapping, renamed/edited/archived records, atomic rollback, explicit retries,
renamed management commands and platform tenant/account provisioning.
The HTTP workflow also verifies create/list/profile/archive behavior over actual
camelCase JSON. It is reusable from the checked-in collection; see the API guide.

## Deployment boundaries

- The regenerated user migration baseline targets fresh BCMS schemas. Existing
  SPAS/IMS databases require an explicit upgrade/import plan; read
  [migrations.md](migrations.md). No production migrations or Java data import ran.
- The production image includes the Gunicorn configuration and readiness probe.
  The Compose bundle includes the reverse proxy configuration and PostgreSQL
  initialization script. Database initialization runs on an empty volume.
- Existing tenant isolation is retained. This port does not simplify the copied
  platform to a single schema or change hosting.
- API tests establish functional and authorization behavior. They are not a
  production load test or a proof of every concurrent transaction interleaving.
- New staff roles must explicitly receive corporate capabilities. Assignment
  fields do not restrict record visibility within a tenant.

Re-run checks against a disposable PostgreSQL database when changing supported
behavior. Keep the API guide, OpenAPI output, collection and tests in agreement.

Account tests cover workspace-admin edits after sign-in, restricted staff directory reads, self-service profile edits and explicit organization grants and revocation.
The account tests also check that login and the current profile agree on the join and sign-in timestamps.

Catalogue tests check deletion of unused services and protection for services linked to archived engagements, approved enquiries or voided bills.

Company deletion tests cover list and detail eligibility, archived profile records, bills, engagements and companies with only a tax identifier.

Client deletion tests cover unused clients and clients linked to active or archived companies, stakeholder assignments and interactions.

Company category checks cover tenant fixture loading and reseeding, role permissions,
case-insensitive duplicates, assignment and clearing, linked deletion conflicts
and company list and profile responses.

Date-default coverage includes partial days, mixed service durations, calendar month ends, missing estimates, manual dates and bill creation retries. Dashboard tests cover the active service count separately from total catalogue entries.
