# Single-tenant billing

The frontend page is `/billing`. Its API base is `/api/v1/company-bill-app`.
This feature uses the existing application database and schema. It does not
require tenant provisioning, subdomains, or tenant-specific migrations.

## Install on an existing application database

Back up the database, then apply `src/main/resources/migration/V5__company_billing.sql`
through the existing Flyway configuration. V1–V4 have not been edited.

For an installation that manages schema changes manually, use
`psql "$DATABASE_URL" --set=ON_ERROR_STOP=1 --file=ops/install-billing.sql` with
the connection's `search_path` set to the application's existing schema.
Use one deployment process, rather than applying a second independent copy.
The SQL is idempotent and does not insert demonstration bills or payments.

The migration expects the existing `company`, `service`, `service_category`,
`permission`, and `permission_category` tables and their permission sequences.
`permission.permission_type` must already match the current entity mapping.
The older V1–V4 scripts do not build the complete application from an empty
database; this feature does not rewrite that historical baseline.

System administrators have access automatically. For other users, grant these
new permissions through Settings → Roles, then sign in again:

- `view_company_bill`: list/read bills, totals, and standing discounts.
- `add_company_bill`: create bills and calculate previews; also grants billing reads.
- `update_company_bill`: record payments and void unpaid bills; also grants billing reads.
- `manage_company_discount`: create, replace, pause, or activate standing discounts.

## API contract

All responses use the existing `ServerResponse` envelope. Successful mutations
return HTTP 200, with envelope status `CREATED` for creation and `SUCCESS`
otherwise. Request validation returns 400; missing bills return 404; conflicting
payment amounts, request keys, or state transitions return 409; denied access
returns 403. Anonymous requests follow the application's existing security entry point.

- `GET /get`: paginated bills, newest first. `offset` is a **zero-based page**,
  `limit` is 1–100 (default 20). Optional filters: `search` (bill number,
  company, client), `companyId`, `status`, `fromDate`, `toDate` (inclusive bill dates).
- `GET /get/{id}`: bill snapshots, totals, and complete payment history.
- `GET /summary`: lifetime NPR totals, excluding void bills. Not affected by list filters.
- `POST /preview`: same input as create; validates and calculates without saving.
- `POST /add`: create an issued bill. See `BillingTypes.BillRequest` and the saved collection.
- `POST /{id}/payments`: append a payment; fields are `requestKey`, `amount`,
  `paidOn`, `method`, optional `reference`, optional `notes`.
- `POST /{id}/void`: void a bill without payments, with a required `reason`.
- `GET /discounts`: paginated company discounts, with `companyId` and `search` filters.
- `GET /discounts/company/{companyId}`: standing rule, or `data: null` if none.
- `PUT /discounts`: upsert the company's one rule. Fields: `companyId`, `type`
  (`PERCENTAGE` or `FIXED`), `value`, optional `categoryId`, `active`, optional `notes`.
- `GET /options/companies?search=`: up to 30 non-deleted company records by name.
- `GET /options/services?search=`: up to 30 active NPR catalogue services by name.
- `GET /options/categories`: non-deleted service categories for discount managers.

## Amounts and state

Amounts are decimal NPR values with at most two fractional digits. Server-side
arithmetic uses `BigDecimal` and HALF_UP rounding at discount and VAT steps.
The server-calculated preview is shown in the bill form; submitted totals are
never trusted. A bill supports up to 50 items, quantities 1–10,000, and a
maximum subtotal/total of NPR 999,999,999,999.99.

Each item stores its description, category, quantity, firm fee, and government
fee. Catalogue fees prefill the form and can be adjusted for quotes. Existing
bills retain their amounts when a service, company name, or discount changes.
Billing currently supports NPR only.

The standing discount reduces eligible firm fees first. A category-scoped rule
only includes catalogue items in that category; custom items have no category.
A standing fixed discount is capped at the eligible fees. The extra bill
discount then reduces the remaining firm fees. Optional VAT applies to the net
firm fees; government fees are added in full. The UI defaults VAT to off and
offers an editable 13% rate when enabled, following the supplied example.
Configure the rate for the bill's actual requirements; this is not automatic tax determination.

Payment methods: `CASH`, `BANK_TRANSFER`, `CHEQUE`, `DIGITAL_WALLET`, `OTHER`.
Partial payments are supported. Recording a payment takes a row lock and rejects
amounts above the current balance. Bills and payments require a UUID
`requestKey`; replay the same key and payload after an uncertain response.
Replays return the original result rather than recording another transaction.
Do not reuse a key for a different bill/payment payload.

Statuses are derived: `UNPAID`, `PARTIALLY_PAID`, `PAID`, `OVERDUE`, `VOID`.
An overdue unpaid or partially paid bill is listed as `OVERDUE`. Void bills
remain in history with their reason and cannot receive payments. Issued bills
and payments cannot be edited or deleted in this release; refunds, credits,
recurring bill generation, sending emails, and payment-gateway charging are not included.

Business dates use `app.billing.time-zone` (default `Asia/Kathmandu`). Browser
printing provides a bill and payment history; it is not a jurisdiction-specific
electronic invoice integration.

## Verification

Run `bash mvnw test` with JDK 25 and Docker running. Billing tests start their
own temporary PostgreSQL 16 containers and do not use the application database.
The migration test creates only prerequisite tables, applies V5 twice, checks
permission counts, and runs Hibernate schema validation on the billing entities.
HTTP tests use an independently generated full application schema in another
container, with Flyway disabled so legacy baseline gaps do not mask billing behavior.

The runnable Postman collection is `postman/collections/billing`. Supply
`baseUrl` (including `/api/v1`), `accessToken`, and an existing `companyId`.
It creates a bill and records a payment, so use an appropriate test database.
`postman collection lint postman/collections/billing` checks the collection structure.

For the frontend, run `npm run build` and `npm run lint`. Existing environment
variables select the API server; no new frontend dependency is required.
