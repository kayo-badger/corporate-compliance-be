# Finora — BCMS Backend Progress Log

_Last updated: 2026-08-25_

## Project Overview
- **App**: Finora (`D:\bipeen\Finora`) — Java 25 / Spring Boot 4.1 Maven REST API for BCMS (Business Compliance Management System).
- **Stack**: PostgreSQL, Flyway, JWT auth (jjwt), RabbitMQ email, Lombok, SpringDoc OpenAPI. Port `8087`. Package `com.fw.finora`.
- **Reference docs**:
  - Contract: `D:\bipeen\api-contract_v1.html` — BCMS API v1 Settings (Users & Roles + Services)
  - UI Prototype: `D:\bipeen\bcms-prototype (8).html` (Settings → Services tab at lines ~1644–1759; "New registration" modal `mService` at line ~1921)

## Conventions Followed
- controller → service interface → impl → `DTO.util.*UtilDto` mapper → repository extending `AbstractRepository`
- `ServerResponse<T>` envelope; `PaginateHelper.pageable(offset, limit, sortBy)`; `SpecUtil.and(eq/search/dateRange/isNull)`
- Exceptions: `CustomApiException`→400, `ValidationException.of(field,msg)`→field errors, `ConflictException`→409
- Engagement service interface named **`EngagementService`** because entity class `entity.service.CompanyService` already exists

---

## Completed Work

### 1. Gap analysis (contract vs codebase)
- ~90% entity alignment; Users API partial; Services API was entirely missing.

### 2. Initial entity bug fix (2026-08-24)
- `Document.java` gained `@ManyToOne Obligation obligation` (`obligation_id`) + `@ManyToOne CompanyService companyService` (`company_service_id`) — resolved broken `mappedBy` pairs.
- All 9 bidirectional pairs in `entity.service` verified.
- `DocumentType` fixed to extend `CreateInfo`.

### 3. Services CRUD — `/api/v1/service-app` (initial)
- Fee validation in `ServiceUtilDto.validateFeeState` (FIXED fee handling).
- Document Types CRUD + Engagement + Obligation APIs built, then **removed per product decision on 2026-08-25** (see §8).

### 4. Soft delete (global)
- `CreateInfo` gained `deletedAt` (`@JsonIgnore`, column `deleted_at`) on ALL entities.
- Specs filter `isNull("deletedAt")`; find-by-id rejects deleted rows; DELETE endpoints set timestamp.

### 5. 2026-08-25 — Feature pruning (per request: "dont need obligation/document currently")
**Deleted controllers + services + DTOs + specs + repos:**
- `ObligationController` + `ObligationService`/`ObligationServiceImpl` + `ObligationRequest`/`ObligationFileRequest`/`ObligationUpdateRequest`/`ObligationResponse`/`ObligationFilterRequest`/`ObligationUtilDto`/`ObligationSpecification`/`ObligationRepository`
- `DocumentTypeController` + `DocumentTypeService`/`DocumentTypeServiceImpl` + `DocumentTypeRequest`/`DocumentTypeResponse`/`DocumentTypeUpdateRequest`/`DocumentTypeFilterRequest`/`DocumentTypeUtilDto`/`DocumentTypeSpecification`/`DocumentTypeRepository`
- `PathConstant` removed `DOCUMENT_TYPE_APP`, `OBLIGATION_APP`, `FILE`

**Deleted entities + enums:**
- `entity/service/ComplianceRule.java` + `DTO/request/ComplianceRuleRequest.java` + `DTO/response/ComplianceRuleResponse.java` + `ComplianceRuleRepository`
- `entity/service/DueRuleKind.java`, `ObligationFrequency.java` (orphaned after ComplianceRule removal; later also `ObligationStatus` with `Obligation`)
- `entity/service/Obligation.java` + `ObligationStatus.java` (and `Document.obligation` FK cleaned)
- `entity/service/Document.java`, `DocumentType.java`, `ServiceDocument.java` (and `DocumentType`/`ServiceDocument` references)
- `CompanyService` stripped `List<Obligation> obligations` / `List<Document> documents`; `EngagementServiceImpl.deleteEngagement()` no longer checks `obligations.isEmpty()`
- `Service` stripped `List<ServiceDocument> requiredDocuments` (kept `List<CompanyService> companyServices` only); `ServiceUtilDto`/`ServiceResponse`/`ServiceRequest`/`ServiceUpdateRequest` stripped `requiredDocumentIds` / `complianceRules[]`
- `ServiceSpecification`, `CompanyService`/`ServiceDocument`/`Document` `JsonIgnoreProperties` cleaned of `complianceRules`/`requiredDocuments`

### 6. 2026-08-25 — ServiceCategory migrated from enum to entity
- **Fixed** `entity/ServiceCategory.java` (was `@Table(name="district")` copy-paste) → `@Table(name="service_category") extends CreateInfo` with `name` (2-120, soft-delete-aware) + `description` (300).
- **Deleted** old enum `entity/service/ServiceCategory.java` (8 values: INCORPORATION…ADVISORY)
- **Created CRUD stack:**
  - `DTO/request/ServiceCategoryRequest.java`, `DTO/update/ServiceCategoryUpdateRequest.java`, `DTO/response/ServiceCategoryResponse.java`, `DTO/filterRequest/ServiceCategoryFilterRequest.java`, `DTO/util/ServiceCategoryUtilDto.java`
  - `repository/ServiceCategoryRepository.java` (`existsByNameIgnoreCaseAndDeletedAtIsNull`)
  - `helper/specificaiton/ServiceCategorySpecification.java`
  - `service/ServiceCategoryService.java` + `service/impl/ServiceCategoryServiceImpl.java` (soft-delete, 400 on duplicate active name)
  - `controller/ServiceCategoryController.java` → `POST /api/v1/service-category-app/add`, `GET /get`, `GET /get/{id}`, `PATCH /update`, `DELETE /delete/{id}`
  - `PathConstant.SERVICE_CATEGORY_APP = "/service-category-app"`
- **Migrated `Service`:** `@Enumerated ServiceCategory category` → `@ManyToOne ServiceCategory category` (`category_id` FK)
- **Updated Service layer:**
  - `ServiceRequest.category` → `Long categoryId @NotNull`
  - `ServiceUpdateRequest.category` → `Long categoryId`
  - `ServiceFilterRequest.category` → `Long categoryId` + `ServiceSpecification` now `eq("category.id", categoryId)`
  - `ServiceResponse.category` → `ServiceCategoryResponse` (`ServiceCategoryResponse.of(entity)`)
  - `ServiceUtilDto` injects `ServiceCategoryRepository`, `findCategory(id)` validates `deletedAt IS NULL`, used in `requestToEntity()`/`setUpdatedValue()`

### 7. 2026-08-25 — Service name reuse + sortOrder fix
- `Service.java` removed `unique=true` on `name` (allows reuse after soft-delete) + uncommented `sortOrder` (`@Column(name="sort_order") @ColumnDefault("0") Integer sortOrder = 0`) — was commented out, but `reorderServices()` requires it.
- `ServiceRepository` added `existsByNameIgnoreCaseAndDeletedAtIsNull(String)` (kept old `existsByNameIgnoreCase` for compat)
- `ServiceCatalogServiceImpl.addService()` / `updateService()` now use `existsByNameIgnoreCaseAndDeletedAtIsNull` (active-only check). Deleted names are now reusable. Note: existing DB `uk_service_name` unique index must be dropped/replaced via Flyway partial index `WHERE deleted_at IS NULL`.

### 8. Refresh token — added then reverted
- Refresh endpoint (`POST /api/v1/auth-app/refresh`) with `RefreshTokenRequest` + `PathConstant.REFRESH` was implemented on 2026-08-25 and reverted per user request. No refresh endpoint remains; `JwtService.generateRefreshToken()` still issued on login but unused.

### 9. Postman collection (`Finora.postman_collection.json`)
- **Before:** 9 folders Auth(3), Users(4), Media(1), Persons(4), Document Types(5), Services(8), Engagements(5), Obligations(6), Companies(4); variables `documentTypeId`, `obligationId`
- **After (2026-08-25):** 7 folders Auth, Users, Media, Persons, Services, Engagements (Company Service), Companies; variables `baseUrl, accessToken, photoPath, userId, imageName, personId, companyId, serviceId, engagementId`
- Services `Add`/`Update` bodies stripped of `requiredDocumentIds` + `complianceRules[]` (now only core fee/billing/governmentBody/sortOrder + `categoryId`)
- Engagements `Delete` renamed from "only without obligations" → "soft"

### 10. Current Service API — `/api/v1/service-app`
| Method | Path | Notes |
|---|---|---|
| POST | `/add` | `name, categoryId!, description, feeType, firmFee, govtFeeType, govtFee, governmentBody, billingFrequency, typicalDuration*, sortOrder` |
| GET | `/get` | filters: `id, categoryId, status, search(name/description), fromDate/toDate, offset/limit/sortBy` |
| GET | `/get/{id}` | detail |
| PATCH | `/update` | `id!` + optional fields + `categoryId` switch via lookup |
| POST | `/{id}/archive`, `/{id}/restore` | status transitions |
| DELETE | `/delete/{id}` | soft delete `deletedAt`; **409 `service_in_use`** if `companyServices` not empty |
| POST | `/reorder` | body `{orderedIds}` |

### 11. Current ServiceCategory API — `/api/v1/service-category-app`
| Method | Path | Notes |
|---|---|---|
| POST | `/add` | `name!, description` |
| GET | `/get` | `id, search, fromDate/toDate, offset/limit/sortBy` |
| GET | `/get/{id}` | detail |
| PATCH | `/update` | `id!` + `name`/`description` |
| DELETE | `/delete/{id}` | soft delete |

### 12. Current entities (post-pruning)
- `Service` (`service`) — `name, category→ServiceCategory, description, status, feeType, firmFee, governmentBody, billingFrequency, typicalDuration*, govtFee*, currency, sortOrder, companyServices`
- `ServiceCategory` (`service_category`) — `name, description` + `CreateInfo`
- `CompanyService` (`company_service`) — `company, service, assignedStaff, status, startDate, completedAt` (no `obligations`/`documents`, no `agreedFee` in current file)
- `Company`, `Client`, `AppUser`, `Roles`, `Permission`, `District`, `Client`, etc. unchanged
- Deleted: `ComplianceRule`, `Obligation`, `Document`, `DocumentType`, `ServiceDocument` + enums `DueRuleKind`, `ObligationFrequency`, `ObligationStatus`, old `ServiceCategory` enum

---

## Prototype Comparison Verdict (Services) — outdated after entity migration
Original 2026-08-24 verdict assumed 8 enum `ServiceCategory` values + `complianceRules[]`/`requiredDocumentIds[]`. After 2026-08-25 migration, category is dynamic (DB-driven) and compliance/document features are removed — prototype still useful for fee/governmentBody/billing visuals, but not 1:1.

---

## Known Gaps / Deferred

1. **Flyway migrations missing** for: `service`, `company_service`, `service_category` (new), plus legacy `compliance_rule`, `service_document`, `obligation`, `document`, `document_type` tables are now obsolete and should be dropped. Existing scripts V1–V3 cover RBAC/district only. `validate` profiles will fail boot until added. *Also need migration to drop `uk_service_name` unique constraint / replace with partial index `WHERE deleted_at IS NULL` if reuse-after-delete is desired.*
2. **Seed data**: prototype 41 catalogue services + 8 initial categories need seed migration.
3. **Role gating**: super_admin-only writes; `@PreAuthorize` pending.
4. **Audit log table** absent.
5. **Reminders tab** (`tt-rm`) — not in contract, not built.
6. **CompanyService.agreedFee** missing in current `CompanyService.java` (was `catalogue_fee_at_attach` gap; now file has no `agreedFee` — needs re-adding if engagement pricing needed).

## Environment Constraints
- Do NOT run maven locally — JAVA_HOME unset; machine lacks JDK 25 (has jdk-17, ms-21.0.10, openjdk-24.0.1 in `~/.jdks`). User compiles themselves.
- Hibernate boot warnings `HHH000247 constraint "...uk..." does not exist` are harmless under `ddl-auto: update`.

---

## Next Steps (suggested order)
1. **V4 migration**: DDL for `service`, `company_service`, `service_category` + drop legacy tables + handle `service.name` unique → partial index.
2. **V5 seed**: 8 service categories + 41 prototype services.
3. Decide and wire super_admin role gating.
4. Restore `CompanyService.agreedFee` if needed.
5. Bikram Sambat utility (if BS_DATE obligations return).

