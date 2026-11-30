# API conventions

Tenant hostname selects the schema. Authenticate using the tenant's JWT; never
accept a schema or tenant ID in a business-resource payload. Resource capabilities
apply across the current workspace, not just records assigned to the caller.

Use `/api/v1/internal/<module>/` with plural resource names. JSON field names
are camelCase; Python model and serializer attributes are snake_case. New APIs
use REST GET/POST/PATCH/DELETE with model representations for create/update.
The inherited user APIs retain their existing message/id responses.

GET list responses are `{count, next, previous, results}`. Use `limit` and `offset`,
`search`, and `ordering` (comma-separated Python field names, `-` descending).
`limit=0` retrieves all authorized results. Districts are an unpaginated array.
Filters accept camelCase and snake_case, with ISO AD dates as YYYY-MM-DD;
BS date fields explicitly end in Bs and validate the supported Nepali calendar.

Unknown/read-only body fields are rejected. Omitted PATCH fields are preserved;
null only clears nullable fields and empty strings only clear optional text.
Audit actors, IDs, UUIDs and timestamps are server controlled. Money uses decimal
strings such as "1250.50". Related IDs resolve only inside the current tenant.

Status codes: 200 read/update/action, 201 create, 204 soft archive; 400 validation,
401 missing/invalid authentication, 403 missing capability, 404 unavailable record,
409 lifecycle or concurrent integrity conflict. Error bodies include `success: false`
and field errors or `detail`. Do not rely on localized database-constraint wording.

Keep documented examples and the runnable Postman collection aligned with the
implementation. Document lifecycle changes and test effective PATCH state,
permissions, tenant isolation and audit attribution.
