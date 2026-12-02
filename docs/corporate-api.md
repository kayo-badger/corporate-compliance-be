# Corporate API contract

Base: `http://<tenant-host>:8000/api/v1/internal`. The React workspace uses these Django APIs. Use the tenant
hostname even when requests connect to a local IP.

See [organization-and-roles-api.md](organization-and-roles-api.md) for editable
organization settings and dynamic role creation/permission assignment.

## Authentication and capabilities

POST `/user-mod/account/login` with `{"persona":"admin","password":"..."}`;
use `tokens.access` as `Authorization: Bearer <token>`. Temporary-password
accounts must use `/user-mod/account/change-password` before accessing business
resources. Inactive/archived accounts and legacy student accounts cannot use them.
Tokens from another tenant are rejected. Public/platform hosts do not expose
these corporate routes. Tenant superusers can administer all corporate resources.

Login and `GET /user-mod/account/me` include read-only account status (`isActive`),
the join date (`dateJoined`), and the most recent sign-in (`lastLogin`).
Both return `mustChangePassword`. When true,
POST `currentPassword` and `newPassword` to `/user-mod/account/change-password`
and use the new access and refresh tokens from the response. Passwords preserve
leading and trailing spaces.

Password recovery uses three POST requests under `/user-mod/account/password-reset/`.

1. Send `{"persona":"<username or email>"}` to `request`. The response is the
   same for known and unknown accounts. A matching active account receives a
   six-digit email code valid for ten minutes. Resending replaces the previous code.
2. Send `persona` and `code` to `verify` to receive the tenant-specific `resetToken`.
3. Send `resetToken` and `newPassword` to `confirm`, then sign in with the new
   password. Successful confirmation consumes the token and completes first-login
   setup. A temporary password must be replaced with a different password.

Admins can assign the editable Client Coordinator, Compliance Officer and Billing Clerk
presets through the existing user and role APIs. See the [default staff roles](organization-and-roles-api.md#default-staff-roles)
for their permissions and the existing-tenant provisioning command.

Other staff need `view_<resource>`, `add_<resource>`, `update_<resource>` or
`delete_<resource>` for GET, POST, PATCH or DELETE respectively. Capability
resources are `client`, `company`, `company_location`, `company_licence`,
`company_stakeholder`, `company_note`, `service_category`, `service`,
`company_service` (engagements), `enquiry_log`, and `log_interaction`.
District lookup needs `view_district`. Service archive/restore/reorder require
`update_service`. Grant capabilities through `/user-mod/roles`; existing roles
receive no new privileges automatically. Access is tenant-wide; relationship
owner and assigned staff fields describe responsibility, not security scope.

## Dashboard

GET `/core/dashboard-summary` returns tenant-local counts for resources the signed-in staff account can view. An inaccessible count is omitted. Counts cover live clients, companies, catalogue entries, enquiries, interactions, staff users and engagements. `totalEngagementsSection` groups open and closed work by status. Temporary-password accounts must complete setup first.

## Common operations

For each collection below: GET lists, POST creates, GET `/{id}` retrieves,
PATCH `/{id}` edits and DELETE `/{id}` soft archives. Districts are read-only.
No PUT. Lists use `{count,next,previous,results}`, with `limit`, `offset`, `search`
and `ordering`. `limit=0` returns all matches. Default order is newest ID first,
except services (sortOrder, name, id). Ordering uses Python field names such as
`ordering=-created_at`. Standard filters: `id`, `fromDate`, `toDate` (inclusive
creation dates); bad dates/IDs and reversed date ranges return 400.

Create returns 201 plus the saved representation, PATCH returns 200 plus the
updated representation, DELETE returns 204. UUID, timestamps, createdBy and
updatedBy are read-only. Unknown/read-only input is rejected. Model invariants
validate effective PATCH state. Decimal values are strings, not floating-point
JSON numbers. See [api-design.md](api-design.md) for errors and null semantics.

Creating or renaming a client, district, company, company contact, licence,
enquiry contact, service, service category or organization display name applies
title case. For example, `vat and pan filing` becomes `VAT and PAN Filing`,
and `eSewa pvt. ltd.` becomes `eSewa Pvt. Ltd.`. Interior connecting words
stay lowercase. Use the intended mixed case for brands and surnames.
Edits to other fields preserve existing names. Free text, identifiers,
email addresses and the organization's legal name retain their supplied casing.

## Workspace account administration

Tenant superusers and members of the active, system-managed Workspace Admin role manage users, custom roles and permission assignments. An administrator can update staff identity details and roles after first sign-in. The password recovery flow handles signed-in accounts. Tenant superuser accounts can only be managed by a tenant superuser.

Staff edit their own names and phone numbers through `PATCH /user-mod/account/me`. For assignment controls, `view_user` grants read access to `/user-mod/staff-directory` and `/user-mod/staff-directory/{id}`, which return active, setup-complete staff contact details. Account and role management endpoints require administrator access. Staff may edit the organization profile when an administrator assigns a custom role granting `update_organization_details`.

## Clients and companies

- `/crm/clients`: required fullName and phone; optional citizenshipNo, email,
  districtId, address, status (ACTIVE default, PROSPECT, DORMANT), relationshipOwnerId.
  An assigned `relationshipOwner` includes `username`, `firstName`, `middleName`, `lastName`, `fullName`, `id` and `email`. The Clients list uses the name or, when absent, the username.
  Filters: status, districtId, relationshipOwnerId. Search name/phone/email/address.
- `/crm/company-categories` lists and creates tenant industry categories. GET, PATCH
  and DELETE on `/crm/company-categories/{id}` read, rename and remove one category.
  A name is required (120 characters maximum) and unique among live categories
  regardless of case. The four capabilities are `view_company_category`,
  `add_company_category`, `update_company_category` and `delete_company_category`.
  A linked company, including an archived company, makes `canDelete` false and
  DELETE returns 409.
- `/crm/companies`: required ownerId, registeredName, companyType. Types:
  PRIVATE_LIMITED, SOLE_PROPRIETORSHIP, PARTNERSHIP, COOPERATIVE, NGO.
  Optional registrationNo, pan, vat, fiscalYearEnd (Ashadha 31 default or Paush 30),
  incorporationDate (AD, cannot be future), websiteUrl, officePhone, whatsapp,
  email, contactPerson, registeringAuthority, registeringOffice, registrationDateBs,
  companyStatus (ACTIVE default, INACTIVE), lastFyAudited, lastAnnualReturnFiled,
  paidUpCapital, currency (NPR default), turnoverBand, employeeBand,
  socialSecurityRegistered, facebookPageUrl, logoUrl and brandColors.
  Send `categoryId` to assign an industry or `null` to clear it. Omitting it
  on PATCH preserves the assignment. List, detail and profile include `categoryId`
  and `categoryName`. Filter the company list by `categoryId`.
  PAN and VAT are optional. A nonblank number belongs to one company per tenant, including archived companies. Both fields on that company may hold the same number. Creates and updates that reuse another company’s number return HTTP 400 on the conflicting field.
  Filters: ownerId, companyType, companyStatus; search registered name/registration/PAN/VAT/owner.
  List, detail and profile responses expose read-only `canDelete`. It is true when the company has no dependent business records. Deletion also requires the company delete permission.
- GET `/crm/companies/{id}/profile`: full company plus live locations, licences,
  stakeholders and notes. Each related section is omitted without its resource's
  view capability. PATCH here edits company scalar fields; manage children via
  their own endpoints. Standard company lists use compact summaries.
- `/crm/company-locations`: companyId plus optional province, districtId,
  municipalityWard, sector, isPrimary. Provinces: KOSHI, MADHESH, BAGMATI, GANDAKI,
  LUMBINI, KARNALI, SUDURPASHCHIM. Filters companyId, province, districtId, sector,
  isPrimary. Setting a primary demotes the old primary atomically with history.
- `/crm/company-licences`: companyId, name, number; optional expiryDateBs.
  Filters companyId, expiryFrom, expiryTo (valid BS dates, inclusive).
- `/crm/company-stakeholders`: companyId, clientId, role: SHAREHOLDER, DIRECTOR,
  MANAGING_DIRECTOR, CHAIRPERSON, PARTNER. Filters companyId, clientId, role.
- `/crm/company-notes`: companyId, content (up to 2,000 characters). Author comes
  from the authenticated account. Filters companyId and authorId.
- GET `/crm/districts`: unpaginated array of 77 `{id,name}` records.

Company child records cannot move to another company. Registration numbers are
unique when nonblank, licence numbers unique per company (both case-insensitive),
and each company/client/stakeholder-role combination is unique among live rows.
Paid-up capital is nonnegative; brandColors allows up to eight #RRGGBB values.
BS dates validate the supported Bikram Sambat calendar, not just their shape.
Turnover bands: UNDER_TWENTY_LAKH, TWENTY_LAKH_TO_ONE_CRORE,
ONE_CRORE_TO_FIVE_CRORE, ABOVE_FIVE_CRORE. Employee bands: ONE_TO_FIVE,
SIX_TO_TWENTY, TWENTY_ONE_TO_FIFTY, FIFTY_ONE_TO_ONE_HUNDRED, ABOVE_ONE_HUNDRED.

```json
{"ownerId": 1, "registeredName": "Example Pvt Ltd", "companyType": "PRIVATE_LIMITED", "registrationNo": "REG-001", "paidUpCapital": "100000.00", "brandColors": ["#256341"]}
```

## Categories and services

- `/catalog/categories`: required name, optional description; search name/description.
- `/catalog/services`: requires a name. Omit `categoryId` or send null to create a service without a category.
  On PATCH, omission preserves the current category and null clears it. Filters categoryId, status,
  feeType, billingFrequency, governmentBody; search name/description/category.
  Fields: description, status (ACTIVE default or ARCHIVED), feeType, firmFee,
  currency, govtFeeType, govtFee, govtFeeNote, billingFrequency, typicalDurationMin,
  typicalDurationMax, typicalDurationUnit, governmentBody, sortOrder.
  The read-only `canDelete` flag is true when no engagement, enquiry or bill line references the service. The caller also needs the delete permission.
- POST `/catalog/services/{id}/archive` or `/restore`: no body; set catalogue
  status ARCHIVED or ACTIVE. Archived services remain in lists (filter status)
  but cannot be assigned to new engagements/enquiries.
- POST `/catalog/services/reorder` with `{"orderedIds":[3,1,2]}`: zero-based
  ordering of the supplied subset. Other services retain order; ties resolve
  by name and ID. Duplicate/missing IDs reject the entire request.

Fee types: FIXED, HOURLY, QUOTE (default), PASSTHROUGH_ONLY. Only FIXED accepts
firmFee and requires it. Government fee types: NONE (default), FIXED, BY_CAPITAL,
BY_CLASS, VARIES, PER_ASSESSMENT; only FIXED accepts/requires govtFee. Switching
types away from FIXED clears an omitted old amount. Fees are nonnegative.
Billing frequency: ONE_OFF (default), MONTHLY, QUARTERLY, YEARLY, EVERY_7_YEARS.
Duration min/max are positive, ordered, and require DAYS/WEEKS/MONTHS when set.
Government bodies: OCR, IRD, DOI, DCSI, WARD, SWC, DAO, OTHER, NONE (default).
Live category/service names are case-insensitively unique.

```json
{"name":"Annual compliance","categoryId":1,"feeType":"FIXED","firmFee":"5000.00","currency":"NPR","govtFeeType":"FIXED","govtFee":"1000.00","billingFrequency":"YEARLY"}
```

## Engagements

Creating an engagement creates one linked single-service bill in the same tenant
transaction. Supply an optional UUID `requestKey` on POST to replay a successful
submission with the same payload and account (200). A reused key with a different
payload returns 409. Updates, board moves and archives preserve the original bill.

The board lists cards with `ordering=board_position,start_date,id`. Staff with
`update_company_service` can POST `/engagements/{id}/reorder` with the column
`status`, an `anchorId` in the same column, and `placement` of `before` or
`after`. The move updates the workspace order atomically and preserves the
relative order of all other cards, including those hidden by filters. Changing
status resets the card's position in its new column.

Collection `/engagements/` (final slash); individual records `/engagements/{id}`
(no final slash). Required companyId and serviceId; optional assignedStaffId,
agreedFee, status, priority, startDate and completedAt. Filters companyId,
serviceId, assignedStaffId, status and priority. Search company/service/staff name.
Responses include `assignedStaffName` with the staff member’s name, falling back to their username. Unassigned engagements return null.

Status: PENDING default, IN_PROGRESS, COMPLETED, CANCELLED. Priority: LOW default,
MEDIUM, HIGH. agreedFee snapshots the service firm fee when omitted; explicit
null means unquoted. Currency snapshots the service currency and is read-only.
Catalogue changes do not rewrite agreed fees. companyId/serviceId are immutable;
create another engagement for another relationship. Only one live PENDING or
IN_PROGRESS engagement can exist for each company/service pair.

COMPLETED auto-stamps completedAt when omitted. Explicit completion timestamps
must not be future or before startDate. Reopening clears an omitted completedAt;
other statuses cannot have a completion time. Related company/service must be
live when assigned; assigned staff must be active with completed password setup.
An engagement cannot reopen on an archived company. Catalogue service archival
preserves existing engagements and their ongoing status changes.

## Communications

- `/communications/enquiries`: required contactName, contactEmail, contactPhone,
  serviceId; optional contactAddress, description (2,000 chars), assignedStaffId,
  status. Status: PENDING default, DOCUMENT_PENDING, SUBMITTED, GOVERNMENT_REVIEW,
  APPROVED. Filters status, serviceId, assignedStaffId. Search contact name,
  email, phone and description.
- `/communications/interactions`: required clientId, channel, subject; optional
  about, description (5,000 chars), followUpDate (AD). Channels: CALL, EMAIL,
  `Whats App` (WhatsApp), VIBER, IN_PERSON, OFFICE_VISIT. Filters clientId, channel, followUpFrom,
  followUpTo; search subject/about/description/client. Past follow-up dates remain
  valid for recording overdue work.

## Billing

Engagement bills expose `engagementId` and use a quantity of one, the current
workspace date, no due date, zero extra discount and zero tax. Fixed NPR prices
issue immediately with any applicable standing discount. Quoted or hourly work,
missing charges, charges needing conversion to NPR and custom fee overrides
produce a `DRAFT`. Missing line fees are null. Drafts are excluded from summary
totals and cannot accept payments. A fully discounted engagement can have a
zero balance. Existing engagements are not billed retroactively.

All routes below use the tenant API base. Bills are denominated in NPR.
The billing directory accepts any of `view_company_bill`, `add_company_bill`,
or `update_company_bill`. A role with only `manage_company_discount` can
access discounts and their company/category pickers.

| Method | Path | Operation |
| --- | --- | --- |
| GET | `/billing/bills` | Filter by companyId, status, fromDate, toDate or search. Search matches bill number, company or client. Dates filter the issue date. Supports limit/offset. |
| GET | `/billing/bills/{id}` | Issuer and recipient snapshots, line items, discounts, totals, payments and balance. |
| GET | `/billing/bills/summary` | Receivables and overdue balances across the workspace, excluding void bills. |
| POST | `/billing/bills/preview` | Calculate a draft using the active company discount. Requires add_company_bill. |
| POST | `/billing/bills` | Issue the bill. Returns 201 on creation and 200 on an identical retry. Requires add_company_bill. |
| POST | `/billing/bills/{id}/issue` | Issue the existing draft with `firmFee` and `govtFee` in NPR. Uses today's date and the current applicable company discount. Requires add_company_bill. An already issued bill returns 409. |
| POST | `/billing/bills/{id}/payments` | Record a payment. Requires update_company_bill. |
| POST | `/billing/bills/{id}/void` | Void an unpaid bill with a reason. Requires update_company_bill. |
| GET | `/billing/bills/options/companies`, `/billing/bills/options/services` | Search up to 30 live companies or active NPR services. |
| GET | `/billing/bills/options/categories` | Select a current category for a discount. Requires manage_company_discount. |
| GET | `/billing/discounts` | List company rules with search, companyId and pagination. |
| GET, PUT | `/billing/discounts/{companyId}` | Read the rule (204 if absent), or replace it. PUT requires manage_company_discount. |

The preview and issue endpoints take the same payload. A line can use a catalogue
serviceId or a custom description. Fees are per unit. Discounts reduce firm fees
first, then VAT applies to the remaining firm fees. Government fees pass through
at face value. Amounts use two decimal places with half-up rounding.

```json
{
  "requestKey": "12697428-b355-47a7-826a-ac4838b78fdc",
  "companyId": 1,
  "issueDate": "2026-11-30",
  "items": [{"description":"Annual filing","quantity":1,"firmFee":1000,"govtFee":100}],
  "extraDiscountType": "FIXED",
  "extraDiscountValue": 50,
  "taxRate": 13
}
```

Payments take a fresh UUID requestKey, amount, paidOn, method and optional reference
and notes. Reuse the same key when retrying the same submission. Overpayments and
conflicting key reuse return 409. A posted payment prevents voiding. An open bill
past its due date is OVERDUE, including after a partial payment. Issue and payment
dates use the workspace application's Asia/Kathmandu calendar.

A discount PUT takes companyId, type (FIXED or PERCENTAGE), value, active, optional
categoryId and notes. Pausing or replacing a rule affects future bills. Issued bills
preserve the company, issuer, fees, discount amounts and tax used at issue time.
Workspaces without organization details print their tenant name.

## Archiving and audit

DELETE never physically deletes business history. Archived records disappear
from list/detail APIs and cannot be newly assigned. Existing references retain
historical readability. Owned companies, company stakeholder assignments and logged
interactions block client deletion, including archived rows. Client lists and details
return the read-only `canDelete` flag. The delete permission is also required.
Any linked bill or engagement blocks company
archival, including paid or voided bills and completed, cancelled or archived
engagements. Company locations, licences, stakeholders, notes and standing discounts
also block company deletion, including archived rows. The company's own PAN and VAT
are profile attributes and do not block deletion. Any linked engagement, enquiry or bill line blocks service deletion,
including archived records and lines on voided bills.
Live services block category deletion. These guards return 409.
Soft-deleting a company does not cascade-delete its profile history.

Every mutation records its actor and simple-history snapshot. The audit registry
supports the corporate permission resources via `/audit-mod/` (see Swagger).
Corporate records are also registered in Django admin with history and physical
deletion disabled. Admin/model code must still preserve lifecycle invariants.

## Runnable workflow

The local Postman collection creates a client/company/category/service,
engagement, enquiry, interaction and company profile children, verifies listing,
fees, profile data, validation and archive guards, then verifies that the billed company and its owner remain accessible.
It requires an administrative account and writes data; target a disposable tenant.
Pass baseUrl, tenantHost, username and password at runtime; do not commit tokens
or real passwords. Login captures a temporary token for the collection run.

```bash
postman collection lint postman/collections/corporate
postman collection run postman/collections/corporate --no-report-events \
  --env-var 'baseUrl=http://demo.localhost:8000/api/v1/internal' \
  --env-var 'tenantHost=demo.localhost' --env-var 'username=admin' \
  --env-var 'password=<local-test-password>'
```
