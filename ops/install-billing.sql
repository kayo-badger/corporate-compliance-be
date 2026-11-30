-- Alternative for an existing installation that manages its schema manually.
-- Run with psql against the EXISTING application schema, after taking a backup:
-- psql "$DATABASE_URL" --set=ON_ERROR_STOP=1 --file=ops/install-billing.sql
-- Set the connection's search_path to the application schema, never a new tenant.
-- Do not run both installation paths as separate releases. Flyway is preferred.
BEGIN;
\ir ../src/main/resources/migration/V5__company_billing.sql
COMMIT;
