# Implementation Tasks: Disruption Management

## 1. Task Dependency Graph

```mermaid
graph TD
    T01["TASK-DIS-01: Database migration & enums<br/>(V13__create_disruptions_table, DisruptionType/Scope/Status)"]
    T02["TASK-DIS-02: Disruption entity & repository<br/>(Disruption.java, DisruptionRepository.java)"]
    T03["TASK-DIS-03: DTOs & exceptions<br/>(DisruptionDto, CreateDisruptionRequest, UpdateDisruptionRequest, DisruptionNotFoundException)"]
    T04["TASK-DIS-04: DisruptionService with state computation<br/>(CRUD, resolve, computeOperationalState)"]
    T05["TASK-DIS-05: DisruptionController & SecurityConfig<br/>(REST endpoints, staff-only write protection)"]
    T06["TASK-DIS-06: Extend consultation services with operationalState<br/>(LineService, StopService, ScheduleService)"]
    T07["TASK-DIS-07: GlobalExceptionHandler update<br/>(DISRUPTION_NOT_FOUND, DISRUPTION_ALREADY_RESOLVED)"]
    T08["TASK-DIS-08: Backend unit & integration tests<br/>(Entity, Service, Controller tests with MockMvc + Testcontainers)"]
    T09["TASK-DIS-09: Nginx gateway routes<br/>(/api/v1/disruptions/** → Core)"]
    T10["TASK-DIS-10: Frontend types, schemas & API client<br/>(disruption types, disruptionApi.ts, Zod schemas)"]
    T11["TASK-DIS-11: Frontend TanStack Query hooks<br/>(useDisruptionsApi, useCreateDisruption, useUpdateDisruption, useResolveDisruption)"]
    T12["TASK-DIS-12: Staff disruption management UI<br/>(DisruptionsList, DisruptionForm, DisruptionDetail pages + ProtectedRoute)"]
    T13["TASK-DIS-13: Passenger-facing operationalState badges<br/>(Line/Stop/Schedule views show state badge)"]
    T14["TASK-DIS-14: Frontend unit & component tests<br/>(Vitest for components, hooks, API client)"]
    T15["TASK-DIS-15: E2E tests with Playwright<br/>(Staff CRUD flow, passenger sees state)"]
    T16["TASK-DIS-16: Verification & spec coverage<br/>(All Gherkin scenarios have automated tests)"]

    T01 --> T02
    T02 --> T04
    T03 --> T04
    T04 --> T05
    T02 --> T06
    T04 --> T06
    T05 --> T07
    T05 --> T08
    T06 --> T08
    T07 --> T08
    T05 --> T09
    T03 --> T10
    T10 --> T11
    T11 --> T12
    T11 --> T13
    T12 --> T14
    T13 --> T14
    T08 --> T15
    T12 --> T15
    T13 --> T15
    T08 --> T16
    T14 --> T16
    T15 --> T16
```

---

## 2. Actionable Task Breakdown

### Database & Domain Layer

- [ ] **TASK-DIS-01: Create Flyway migration V13 and disruption enums**
  - **Type:** Database & Backend Development
  - **Repository Area:** `DEV/services/core/src/main/resources/db/migration/` and `DEV/services/core/src/main/java/com/metroisjustabus/core/domain/`
  - **Traceability:** RF-007, RF-008, RF-009
  - **Dependencies:** None
  - **Description:** Create `V13__create_disruptions_table.sql` with `disruptions` table (id UUID PK, type VARCHAR ENUM, message TEXT, scope_type VARCHAR ENUM, line_id UUID nullable FK→lines, stop_ids JSONB nullable, planned_trip_id UUID nullable FK→planned_trips, start_time TIMESTAMPTZ nullable, end_time TIMESTAMPTZ nullable, status VARCHAR ENUM, resolved_at TIMESTAMPTZ nullable, created_by UUID FK→users, created_at, updated_at). Add GIN index on stop_ids, B-tree indexes on status, line_id, planned_trip_id. Add CHECK constraints enforcing scope-specific field requirements. Create `DisruptionType.java`, `DisruptionScope.java`, `DisruptionStatus.java`, `OperationalState.java` enums.
  - **Completion Condition:** Migration applies cleanly in PostgreSQL container; enum values match design; `DisruptionTypeTest` and constraint validation tests pass.

- [ ] **TASK-DIS-02: Create Disruption entity and repository**
  - **Type:** Backend Development
  - **Repository Area:** `DEV/services/core/src/main/java/com/metroisjustabus/core/domain/`
  - **Traceability:** RF-007, RF-008, RF-009, RF-011
  - **Dependencies:** TASK-DIS-01
  - **Description:** Create `Disruption.java` JPA entity mapping the `disruptions` table with all fields, `@PrePersist`/`@PreUpdate` hooks for timestamps. Create `DisruptionRepository.java` extending `JpaRepository` with methods: `findByStatus(DisruptionStatus)`, `findByStatusAndLineId(...)`, `findActiveByLineId(UUID, Instant)`, `findActiveByStopId(UUID, Instant)`, `findActiveByPlannedTripId(UUID, Instant)`, `findAllByStatus(...)`.
  - **Completion Condition:** `DisruptionRepositoryTest` passes against Testcontainers PostgreSQL; entity mapping verified with `DisruptionTest`.

### Service & API Layer

- [ ] **TASK-DIS-03: Create disruption DTOs and exceptions**
  - **Type:** Backend Development
  - **Repository Area:** `DEV/services/core/src/main/java/com/metroisjustabus/core/dto/` and `.../exception/`
  - **Traceability:** RF-007, RF-008, RF-009
  - **Dependencies:** TASK-DIS-01
  - **Description:** Create records: `CreateDisruptionRequestDto` (with Jakarta validation: type not null, message not blank, scopeType not null, conditional field validation), `UpdateDisruptionRequestDto` (all optional), `DisruptionResponseDto` (full representation including operationalState). Create `DisruptionNotFoundException` and `DisruptionAlreadyResolvedException`.
  - **Completion Condition:** DTO validation unit tests pass; `GlobalExceptionHandlerTest` updated for new exceptions.

- [ ] **TASK-DIS-04: Implement DisruptionService with state computation**
  - **Type:** Backend Development
  - **Repository Area:** `DEV/services/core/src/main/java/com/metroisjustabus/core/service/`
  - **Traceability:** RF-007, RF-008, RF-009, RF-011, RF-013
  - **Dependencies:** TASK-DIS-02, TASK-DIS-03
  - **Description:** Implement `DisruptionService` with: `createDisruption(dto, staffUserId)` (validates scope fields, sets status ACTIVE), `updateDisruption(id, dto)`, `resolveDisruption(id)` (idempotent), `getDisruption(id)`, `listDisruptions(statusFilter)`, and `computeOperationalState(lineId, stopId, plannedTripId, referenceTime)` which queries ACTIVE disruptions matching the resource and applies precedence CANCELLED > DIVERTED > DELAYED > NORMAL, considering period bounds. Use `Instant.now()` as default reference time.
  - **Completion Condition:** `DisruptionServiceTest` passes with unit tests covering create, update, resolve, idempotent resolve, state computation for each precedence level, and period-bound evaluation. Test names follow `Method_Scenario_ExpectedResult`.

- [ ] **TASK-DIS-05: Create DisruptionController and update SecurityConfig**
  - **Type:** Backend Development
  - **Repository Area:** `DEV/services/core/src/main/java/com/metroisjustabus/core/controller/` and `.../security/`
  - **Traceability:** RF-007, RF-009, RF-051, RF-017
  - **Dependencies:** TASK-DIS-04
  - **Description:** Create `DisruptionController` with `@RequestMapping("/api/v1/disruptions")` exposing: `GET /` (public, optional `status` param), `GET /{id}` (public), `POST /` (staff only, returns 201), `PATCH /{id}` (staff only), `POST /{id}/resolve` (staff only). Update `SecurityConfig` to permit `GET /api/v1/disruptions/**` unauthenticated and require `hasAuthority('ROLE_staff')` (or role check) for POST/PATCH on disruptions. Add role verification in service layer for defense in depth.
  - **Completion Condition:** Controller compiles; `DisruptionControllerTest` with MockMvc verifies 401 for unauthenticated POST, 403 for passenger POST, 201 for staff POST, and 200 for public GET.

- [ ] **TASK-DIS-06: Extend consultation services with operationalState**
  - **Type:** Backend Development
  - **Repository Area:** `DEV/services/core/src/main/java/com/metroisjustabus/core/service/`
  - **Traceability:** RF-011, RF-013
  - **Dependencies:** TASK-DIS-02, TASK-DIS-04
  - **Description:** Extend `LineService`, `StopService`, and `ScheduleService` to call `disruptionService.computeOperationalState(...)` when building DTOs for line, stop, schedule, and planned trip responses. Add `operationalState` field to `LineDto`, `StopDto`, `ScheduleDto`, `PlannedTripDto`, and `DailyOccurrenceDto`. Accept optional `referenceTime` query param (defaults to server time).
  - **Completion Condition:** `LineServiceTest`, `StopServiceTest`, `ScheduleServiceTest` pass with operationalState assertions; integration tests verify state appears in API responses.

- [ ] **TASK-DIS-07: Update GlobalExceptionHandler**
  - **Type:** Backend Development
  - **Repository Area:** `DEV/services/core/src/main/java/com/metroisjustabus/core/exception/`
  - **Traceability:** RF-009
  - **Dependencies:** TASK-DIS-05
  - **Description:** Add handlers for `DisruptionNotFoundException` → HTTP 404 `DISRUPTION_NOT_FOUND`, and `DisruptionAlreadyResolvedException` → HTTP 409 `DISRUPTION_ALREADY_RESOLVED`.
  - **Completion Condition:** `GlobalExceptionHandlerTest` passes for new exception mappings.

### Testing (Backend)

- [ ] **TASK-DIS-08: Backend unit and integration tests**
  - **Type:** Backend Testing
  - **Repository Area:** `DEV/services/core/src/test/java/com/metroisjustabus/core/`
  - **Traceability:** RF-007, RF-008, RF-009, RF-011, RF-013
  - **Dependencies:** TASK-DIS-05, TASK-DIS-06, TASK-DIS-07
  - **Description:** Write tests following `Method_Scenario_ExpectedResult` naming:
    - `DisruptionService_createLineScopeDelay_returnsActiveDisruption`
    - `DisruptionService_createStopsScope_returnsDisruptionWithStopIds`
    - `DisruptionService_resolveActiveDisruption_setsStatusResolved`
    - `DisruptionService_resolveAlreadyResolved_isIdempotent`
    - `DisruptionService_computeState_cancellationOverridesDelay_returnsCancelled`
    - `DisruptionService_computeState_noDisruptions_returnsNormal`
    - `DisruptionService_computeState_periodExpired_returnsNormal`
    - `DisruptionController_postAsPassenger_returns403`
    - `DisruptionController_postUnauthenticated_returns401`
    - `DisruptionController_getActiveList_returns200WithActiveOnly`
    - `LineController_getLineWithActiveDelay_includesOperationalStateDelayed`
  - **Completion Condition:** All tests pass with `mvn test` against Testcontainers PostgreSQL; coverage ≥ 80% on new code.

### Gateway

- [ ] **TASK-DIS-09: Configure Nginx routes for disruptions API**
  - **Type:** Infrastructure / DevOps
  - **Repository Area:** `docker/` (Nginx config)
  - **Traceability:** RF-007, RF-009, RF-011, RF-013
  - **Dependencies:** TASK-DIS-05
  - **Description:** Add Nginx location block routing `/api/v1/disruptions/**` to Core Service upstream. Ensure GET requests are routed without auth headers stripped; POST/PATCH pass through Authorization header.
  - **Completion Condition:** `curl` against local gateway returns disruption endpoints; rate limiting applied to public GET per conventions.

### Frontend

- [ ] **TASK-DIS-10: Create frontend disruption types, Zod schemas, and API client**
  - **Type:** Frontend Development
  - **Repository Area:** `DEV/frontend/src/types/` and `DEV/frontend/src/features/disruption/`
  - **Traceability:** RF-007, RF-009, RF-011, RF-013
  - **Dependencies:** TASK-DIS-03
  - **Description:** Create `types/disruption.ts` with `DisruptionType`, `DisruptionScope`, `DisruptionStatus`, `OperationalState` enums and Zod schemas (`DisruptionSchema`, `CreateDisruptionRequestSchema`). Create `features/disruption/disruptionApi.ts` with `getDisruptions(status?)`, `getDisruption(id)`, `createDisruption(dto)`, `updateDisruption(id, dto)`, `resolveDisruption(id)` using fetch with Bearer token from `useAuthStore`.
  - **Completion Condition:** `npm run type-check` passes; Zod schemas validate correctly in unit tests.

- [ ] **TASK-DIS-11: Create TanStack Query hooks for disruptions**
  - **Type:** Frontend Development
  - **Repository Area:** `DEV/frontend/src/features/disruption/`
  - **Traceability:** RF-007, RF-009
  - **Dependencies:** TASK-DIS-10
  - **Description:** Create `useDisruptionsApi.ts` with `useDisruptions(status?)`, `useDisruption(id)`, `useCreateDisruption()`, `useUpdateDisruption()`, `useResolveDisruption()` hooks using TanStack Query mutations with cache invalidation on success.
  - **Completion Condition:** Hooks return data correctly in Vitest tests; mutations invalidate `['disruptions']` query cache.

- [ ] **TASK-DIS-12: Build staff disruption management UI**
  - **Type:** Frontend Development
  - **Repository Area:** `DEV/frontend/src/features/disruption/` and `DEV/frontend/src/pages/`
  - **Traceability:** RF-007, RF-009, RF-051, RF-017, RNF-012
  - **Dependencies:** TASK-DIS-11
  - **Description:** Create `DisruptionsList.tsx` (table with type badge, scope, message, status, actions), `DisruptionForm.tsx` (create/edit form with type selector, scope selector with conditional line/stop/trip pickers, period datetime pickers, message textarea), `DisruptionDetail.tsx` (view + resolve button). Add pages `/staff/disruptions`, `/staff/disruptions/new`, `/staff/disruptions/:id`. Create `ProtectedRoute` component that redirects non-staff users. Add "Staff" nav link in Navbar visible only when `user.role === 'staff'`. Add routes in `App.tsx`.
  - **Completion Condition:** Components render correctly; Vitest component tests pass; navigating to `/staff/disruptions` as passenger redirects to home; staff can create, edit, and resolve disruptions.

- [ ] **TASK-DIS-13: Add operationalState badges to passenger views**
  - **Type:** Frontend Development
  - **Repository Area:** `DEV/frontend/src/features/network/`
  - **Traceability:** RF-011, RF-013, RNF-012
  - **Dependencies:** TASK-DIS-11
  - **Description:** Add `OperationalStateBadge` component (color-coded: NORMAL=green, DELAYED=amber, CANCELLED=red, DIVERTED=blue). Integrate into `LinesList.tsx`, `LineDetail.tsx`, `StopsList.tsx`, `StopDetail.tsx`, `LineSchedules.tsx` to display `operationalState` from API responses.
  - **Completion Condition:** Badge renders with correct color per state in Vitest tests; passenger views show state from API.

- [ ] **TASK-DIS-14: Frontend unit and component tests**
  - **Type:** Frontend Testing
  - **Repository Area:** `DEV/frontend/src/features/disruption/__tests__/` and `DEV/frontend/src/features/network/__tests__/`
  - **Traceability:** RF-007, RF-009, RF-011, RF-013
  - **Dependencies:** TASK-DIS-12, TASK-DIS-13
  - **Description:** Write Vitest + React Testing Library tests:
    - `DisruptionsList_rendersActiveAndResolvedDisruptions`
    - `DisruptionForm_validatesRequiredFields_showsErrors`
    - `DisruptionForm_staffSubmitsLineDelay_createsDisruption`
    - `OperationalStateBadge_delayed_rendersAmberBadge`
    - `OperationalStateBadge_cancelled_rendersRedBadge`
    - `disruptionApi_createDisruption_sendsBearerToken`
    - `ProtectedRoute_passengerUser_redirectsToHome`
    - `ProtectedRoute_staffUser_rendersChildren`
  - **Completion Condition:** `npm run test:unit` passes with ≥ 85% coverage on new files.

### E2E & Verification

- [ ] **TASK-DIS-15: End-to-end Playwright tests**
  - **Type:** System / E2E Testing
  - **Repository Area:** `DEV/frontend/e2e/`
  - **Traceability:** RF-007, RF-008, RF-009, RF-011, RF-013, RF-051
  - **Dependencies:** TASK-DIS-08, TASK-DIS-12, TASK-DIS-13
  - **Description:** Add Playwright tests:
    1. Staff login → navigate to `/staff/disruptions` → create DELAY disruption on a line → verify it appears in list with ACTIVE status.
    2. Staff resolves the disruption → verify status changes to RESOLVED.
    3. Passenger (unauthenticated) visits line detail → sees DELAYED badge while disruption is ACTIVE.
    4. Passenger queries `GET /api/v1/disruptions?status=ACTIVE` → sees the disruption.
    5. Passenger role user attempts to access `/staff/disruptions` → redirected.
  - **Completion Condition:** `npx playwright test` passes in containerized environment.

- [ ] **TASK-DIS-16: Verify spec coverage and produce evidence report**
  - **Type:** Verification
  - **Repository Area:** `openspec/changes/disruption-management/`
  - **Traceability:** All RF-007/008/009/011/013/051
  - **Dependencies:** TASK-DIS-08, TASK-DIS-14, TASK-DIS-15
  - **Description:** Map each Gherkin scenario in `specs/disruption-management/spec.md` to its corresponding automated test. Verify all scenarios have test coverage. Document in a verification report.
  - **Completion Condition:** Every `#### Scenario:` in the spec has a named test; evidence report produced.

---

## 3. Deferred / Out-of-Scope Items

- Push/SMS/email notification delivery for disruption events (handled by Notification Service, RF-038…RF-047).
- Disruption history/analytics dashboard (RF-054…RF-056, separate capability).
- Automatic disruption detection via GPS or real-time feeds (AS-04).
- Pagination on disruption list endpoints (pilot scale sufficient without it).
