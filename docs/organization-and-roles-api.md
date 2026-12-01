# Organization details and dynamic roles

Base: `http://<tenant-host>:8000/api/v1/internal`. Use a tenant JWT and camelCase
JSON as described in [api-design.md](api-design.md). Both modules operate only
inside the hostname-selected tenant. The frontend reads and edits this profile at `/organization` and manages users and roles at `/user-management`.

## Organization details (`src/core`)

One organization profile describes the workspace itself, separately from CRM
clients/companies. The endpoint is `/core/organization-details`, with no ID or
trailing slash:

- GET returns the full profile (200), or 404 when setup has not been completed.
  Reading never creates a record.
- POST initializes the profile (201). A second initialization returns 409;
  use PATCH to edit the existing profile.
- PATCH partially edits the existing profile (200); an uninitialized profile
  returns 404. Omitted fields are preserved; optional text can be cleared with `""`.
- PUT and DELETE are not supported. The profile cannot be disabled or archived.

`name` is required. Optional text: `legalName`, `tagline`, `registrationNumber`,
`pan`, `vat`, `email`, `phone`, `websiteUrl`, `address` and `logoUrl`.
Email must be valid, URLs must use HTTP/HTTPS, and field lengths are enforced.
Logo is a URL reference; file upload is not part of this endpoint.
Server-controlled `id`, `uuid`, `createdAt`, `updatedAt`, `createdBy`, `updatedBy`
are returned and cannot be supplied by callers. Unknown fields are rejected.

```json
{
  "name": "Example & Associates",
  "legalName": "Example & Associates Pvt Ltd",
  "tagline": "Corporate compliance services",
  "registrationNumber": "REG-001",
  "pan": "123456789",
  "email": "office@example.com",
  "phone": "+977 9800000000",
  "websiteUrl": "https://example.com",
  "address": "Kathmandu, Nepal",
  "logoUrl": "https://example.com/logo.png"
}
```

Permissions are `view_organization_details`, `add_organization_details`, and
`update_organization_details` respectively. Workspace admins and tenant superusers have access. To let another staff member edit the profile in the website, assign a custom role with both view and update permissions.
Only one row per tenant is allowed by database constraints; setup/edits are
transactional. Actor-attributed snapshots and the audit slug `organization-details`
are available through `/audit-mod/trail?resource=organization-details`.
Organization details are also editable through tenant Django admin.
No hard-coded details from the existing frontend are copied into other tenants.

## Dynamic roles (`src/user`)

Staff created by platform administrators at `/dashboard/clients/{id}/users`
receive the protected **Workspace Admin** role by default. This role grants all
application permissions in that tenant, including billing and User Management.
Its membership is controlled by the Workspace Admin checkbox in the platform
panel. Tenant migrations refresh the role when the fixed catalogue changes.

The public platform endpoint `POST /api/control-plane-mod/clients/{id}/users`
accepts an optional `workspace_admin` boolean (default true for staff). Send
false for a restricted account. PATCH the user detail endpoint with the same
field to grant or revoke the role. Omitting it on a normal edit preserves the
assignment. Users created through tenant User Management receive the roles
selected there.

**Django superuser** (formerly **Full access**) sets the separate tenant
`is_superuser` flag and implies staff access. A superuser has all tenant
permissions regardless of role membership. For restricted access, leave both
administrator options off and assign the desired custom roles.

Permission **definitions** remain fixed in fixtures/data migrations. Role names,
codes and selected permission memberships are dynamic. The protected System User role marks an internal account. Custom roles can be created in User Management.

- GET `/user-mod/permissions`: active permissions available for custom roles, grouped by category with an ID, name and codename.
- GET `/user-mod/roles`: paginated list of all nonarchived roles, including
  inactive ones. Supports `search`, `ordering`, `isActive`, `fromDate`, `toDate`.
  `?assignable=true&limit=0` returns active custom roles for the user picker.
- POST `/user-mod/roles`: create a role (201).
- GET `/user-mod/roles/{id}`: retrieve one role (200).
- PATCH `/user-mod/roles/{id}`: edit name, isActive or selected permissions (200).
- DELETE `/user-mod/roles/{id}`: soft archive (204); 409 while assigned to any
  nonarchived user. Reassign its users first. Historical memberships are retained.

Workspace administrators and tenant superusers manage accounts, roles and permission assignments. Staff with `view_user` can use the read-only staff directory for assignment controls. Signed-in staff edit their own profile from the account menu.

Create a role using IDs from the permission catalogue:

```json
{
  "name": "Compliance Officer",
  "codename": "COMPLIANCE_OFFICER",
  "permissionIds": [9, 13],
  "isActive": true
}
```

IDs above are illustrative; resolve real IDs from `/user-mod/permissions`.
`codename` is optional on creation: it defaults to an uppercase underscore code
derived from the name. Supplied codes are normalized to uppercase and must start
with a letter, followed by letters/digits/underscores/hyphens. Codes cannot change
after creation. Names and codes are case-insensitively unique, including archived
roles. `SYSTEM-USER` and `STUDENT` are reserved internal codes.

Responses contain the saved role, audit metadata and nested `permissions`
(`[{id,name,codename}]`). `permissionIds` is write-only. An omitted `permissionIds`
on PATCH preserves membership; `[]` explicitly clears it; an array replaces the
entire selection. Missing, inactive or duplicate permission IDs reject the whole
write. `isSystemManaged`, actor fields and nested `permissions` are read-only;
unknown input is rejected. Internal roles cannot be edited, disabled or archived.

```json
{"name": "Senior Compliance Officer", "permissionIds": [9, 13, 17]}
```

Use the role ID in the existing POST `/user-mod/users` or PATCH
`/user-mod/users/{id}` payload: `{"roles":[<roleId>]}`. Only active, nonarchived
custom roles are assignable. Role assignment locks roles against concurrent
deactivation/archival. Deactivating an assigned role retains memberships but
suspends its permissions; reactivating restores them. Permission replacement,
clearing and deactivation take effect on existing JWT sessions on their next
request. Users with overlapping roles retain permissions from other active roles.

Role writes and permission changes are transactional with actor-attributed
simple-history snapshots, including M2M memberships. New migrations are described
in [migrations.md](migrations.md); no permission-definition CRUD is introduced.

## Default staff roles

The first tenant account provisions three editable roles. Assign them in User
Management. Permissions apply across the tenant and combine across active roles.

| Role | Initial access |
| --- | --- |
| Client Coordinator | Create and update clients, enquiries and interactions. Look up companies, districts, services, categories and staff. |
| Compliance Officer | Create and update companies, locations, licences, stakeholders, notes and engagements. Look up clients, districts, staff and the service catalogue. |
| Billing Clerk | View and issue bills, record payments and void bills. Billing provides its own company and service lookups. |

For restricted staff, leave Workspace Admin and Django superuser disabled.
Additional roles grant their permissions alongside the selected role. The staff roles start without delete,
account administration, catalogue editing or standing-discount management permissions.
The model binds payments and voids to the same permission.

For an existing tenant, run `python manage.py seed_roles <schema_name>` in the
backend environment. Both provisioning paths read `user_role.json` and resolve
permission codenames inside the tenant. Repeated runs preserve existing names,
permissions, memberships and archives. A name or code already in use is skipped.

## Local HTTP verification

`postman/collections/core-and-roles` exercises organization setup/editing,
duplicate setup, validation, permission lookup, custom role creation/replacement,
internal role protection and soft archival. Run it only on a disposable tenant:
it edits the singleton organization profile and retains that profile afterward.

```bash
postman collection lint postman/collections/core-and-roles
postman collection run postman/collections/core-and-roles --no-report-events \
  --env-var 'baseUrl=http://demo.localhost:8000/api/v1/internal' \
  --env-var 'tenantHost=demo.localhost' --env-var 'username=admin' \
  --env-var 'password=<local-test-password>'
```
