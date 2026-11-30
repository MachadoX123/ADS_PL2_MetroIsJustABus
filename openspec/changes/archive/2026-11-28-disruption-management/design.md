# Design: Disruption Management

## Context

See proposal.md — Why. The Core Service (`DEV/services/core`) already owns lines, stops, schedules, planned trips, daily occurrences, and user authentication with RBAC (staff vs. passenger). The Web App (`DEV/frontend`) is a React 19 SPA with TanStack Query and Zustand. Nginx routes `/api/v1/**` traffic. Disruptions are a new domain owned by the Core Service, consistent with the system decomposition where Core owns "Rede, horários, disrupções, contas/autenticação e ocupação" (REQ/REQUISITOS.md §6.2).

## Goals / Non-Goals

**Goals:**
- Staff-only REST API for disruption CRUD and resolve lifecycle at `/api/v1/disruptions`
- Public read access to active disruptions for passengers (per AS-19)
- Disruption-derived `operationalState` computed and included in line, stop, schedule, and trip consultation responses
- State precedence: CANCELLED > DIVERTED > DELAYED > NORMAL
- Period-aware disruption evaluation (disruptions with start/end datetimes apply only within their window)
- Follow existing conventions: REST `/api/v1/{resource}` plural, snake_case tables, Flyway migrations, standard error shape, HTTP status codes

**Non-Goals:**
- Automatic disruption detection via GPS (per AS-04)
- Push/SMS/email notification delivery (separate Notification Service capability, RF-038…RF-047)
- Disruption analytics dashboard
- Real-time position tracking

## Decisions

### Decision: Disruption entity owned by Core Service
**Chosen**: Store disruptions in `core_db` with a new `disruptions` table, managed by Core Service.
**Alternatives**: Separate Disruption Service, or store in Notification Service.
**Rationale**: Per REQ/REQUISITOS.md §6.2, Core owns disruptions. Disruptions are tightly coupled to lines/stops/trips which already live in Core. Keeps the data model cohesive and avoids cross-service joins for passenger queries.

### Decision: Disruption scope as polymorphic fields (nullable FKs)
**Chosen**: Single `disruptions` table with nullable `line_id`, `stop_ids` (JSONB array), `planned_trip_id`, and a `scope_type` enum column (`LINE`, `STOPS`, `TRIPS`, `PERIOD`). Period is modeled via `start_time` / `end_time` nullable timestamp columns.
**Alternatives**: Separate join tables per scope type; separate tables per scope.
**Rationale**: A single table with nullable FKs is simpler for the pilot scale (~20 lines, ~300 stops per AS-16) and avoids complex multi-table inserts. JSONB array for stop IDs allows efficient querying of stop-scope disruptions. The `scope_type` enum makes the targeting explicit and queryable.

### Decision: Operational state computed at query time (not materialized)
**Chosen**: Compute `operationalState` dynamically when serving line/stop/schedule/trip consultation requests, by querying ACTIVE disruptions that match the resource and evaluating precedence rules.
**Alternatives**: Materialize state into a column on each resource; event-driven state propagation.
**Rationale**: Disruptions are low-frequency (manual staff entry), and the pilot scale is small. Computing at query time avoids consistency issues between disruption state and resource state, and naturally handles period-bounded disruptions that expire. For the pilot scale this is performant enough; caching can be added later.

### Decision: State precedence CANCELLED > DIVERTED > DELAYED > NORMAL
**Chosen**: When multiple ACTIVE disruptions affect the same resource, CANCELLATION always wins, then DIVERSION, then DELAY, else NORMAL.
**Alternatives**: Most recent disruption wins; most severe by staff judgment.
**Rationale**: CANCELLATION is the most impactful state for passengers (trip won't run). This deterministic precedence is simple to explain, test, and document.

### Decision: Staff-only write endpoints enforced server-side
**Chosen**: `POST`, `PATCH`, and `POST .../resolve` on `/api/v1/disruptions/**` require JWT with `role=staff`. `GET` endpoints are public. Enforcement via Spring Security `SecurityConfig` with role-based matchers plus service-layer role check.
**Alternatives**: Frontend-only restriction; separate staff API gateway.
**Rationale**: Per AS-02, staff uses the same web app in a protected section, but server-side authorization is mandatory (project context rule). Defense in depth: both Spring Security matcher and service-layer role verification.

### Decision: REST API structure
**Chosen**:
- `GET /api/v1/disruptions?status=ACTIVE|RESOLVED` — list disruptions (public)
- `GET /api/v1/disruptions/{id}` — get single disruption (public)
- `POST /api/v1/disruptions` — create disruption (staff only)
- `PATCH /api/v1/disruptions/{id}` — update disruption (staff only)
- `POST /api/v1/disruptions/{id}/resolve` — resolve disruption (staff only)

**Alternatives**: Nested under `/api/v1/lines/{id}/disruptions`, GraphQL.
**Rationale**: Flat `/api/v1/disruptions` resource follows the convention of REST routes at `/api/v1/{resource}` plural. Disruptions are a first-class resource that can span multiple lines/stops/trips, so nesting under a single line would be misleading.

### Decision: Error handling and HTTP status codes
**Chosen**: Standard error shape `{ "error": { "code": "...", "message": "..." } }` with codes: `DISRUPTION_NOT_FOUND` (404), `VALIDATION_ERROR` (400), `UNAUTHORIZED` (401), `FORBIDDEN` (403), `DISRUPTION_ALREADY_RESOLVED` (409).
**Rationale**: Matches existing `GlobalExceptionHandler` pattern and project conventions (HTTP 400/401/403/404/409/422).

### Decision: Frontend staff section as protected routes
**Chosen**: Add `/staff/disruptions` routes in the React SPA, guarded by `ProtectedRoute` checking `useAuthStore` role === 'staff'. Staff navigation link visible only when authenticated as staff.
**Alternatives**: Separate admin app.
**Rationale**: Per AS-02, no separate backoffice app. Single SPA with role-guarded routes.

## Data Model

### Entity Relationships

```
Disruption (N) ---- (0..1) Line          [line_id FK, scope_type=LINE]
Disruption (N) ---- (N) Stop           [stop_ids JSONB array, scope_type=STOPS]
Disruption (N) ---- (0..1) PlannedTrip  [planned_trip_id FK, scope_type=TRIPS]
Disruption (standalone)                 [scope_type=PERIOD, start_time/end_time]
```

### Core Entities

**Disruption**: `id` (UUID), `type` (ENUM: DELAY, CANCELLATION, DIVERSION, OTHER), `message` (TEXT), `scopeType` (ENUM: LINE, STOPS, TRIPS, PERIOD), `lineId` (UUID nullable), `stopIds` (JSONB nullable), `plannedTripId` (UUID nullable), `startTime` (TIMESTAMPTZ nullable), `endTime` (TIMESTAMPTZ nullable), `status` (ENUM: ACTIVE, RESOLVED), `resolvedAt` (TIMESTAMPTZ nullable), `createdBy` (UUID FK → users), `createdAt`, `updatedAt`

**Key Constraints**:
- `scope_type=LINE` → `line_id` NOT NULL, `stop_ids` NULL, `planned_trip_id` NULL
- `scope_type=STOPS` → `stop_ids` NOT NULL and non-empty, `line_id` NULL, `planned_trip_id` NULL
- `scope_type=TRIPS` → `planned_trip_id` NOT NULL, `line_id` NULL, `stop_ids` NULL
- `scope_type=PERIOD` → `start_time` and `end_time` NOT NULL, `end_time > start_time`
- `status=RESOLVED` → `resolved_at` NOT NULL
- CHECK constraint enforcing scope-specific field requirements

### Extended Response Fields

Line, Stop, Schedule, and PlannedTrip DTOs gain an `operationalState` field (ENUM: NORMAL, DELAYED, CANCELLED, DIVERTED) computed from ACTIVE disruptions.

## API Contracts

### POST /api/v1/disruptions (staff only)
Request:
```json
{
  "type": "DELAY",
  "message": "Heavy traffic on main avenue",
  "scopeType": "LINE",
  "lineId": "uuid-of-line",
  "startTime": null,
  "endTime": null
}
```
Success (201 Created):
```json
{
  "id": "uuid",
  "type": "DELAY",
  "message": "Heavy traffic on main avenue",
  "scopeType": "LINE",
  "lineId": "uuid-of-line",
  "stopIds": null,
  "plannedTripId": null,
  "startTime": null,
  "endTime": null,
  "status": "ACTIVE",
  "resolvedAt": null,
  "createdBy": "staff-user-uuid",
  "createdAt": "2026-11-24T10:00:00Z",
  "updatedAt": "2026-11-24T10:00:00Z"
}
```

### GET /api/v1/disruptions?status=ACTIVE (public)
Returns list of disruptions filtered by status.

### PATCH /api/v1/disruptions/{id} (staff only)
Request body: partial update of `message`, `startTime`, `endTime`, `scopeType`, and scope target fields.

### POST /api/v1/disruptions/{id}/resolve (staff only)
Transitions status to RESOLVED, sets `resolvedAt`.

## Sequence Diagrams

### Staff registers a disruption

```mermaid
sequenceDiagram
    autonumber
    actor Staff
    participant Web as Web App (Staff Section)
    participant Core as Core Service
    participant DB as PostgreSQL (core_db)

    Staff->>Web: Fill disruption form (type, scope, message)
    Web->>Core: POST /api/v1/disruptions (Bearer staff JWT)
    Core->>Core: Validate JWT role=staff
    Core->>Core: Validate scope fields per scopeType
    Core->>DB: INSERT INTO disruptions (...)
    DB-->>Core: disruption row
    Core-->>Web: 201 Created { disruption }
    Web-->>Staff: Show success, refresh disruption list
```

### Passenger consults a line with active disruption

```mermaid
sequenceDiagram
    autonumber
    actor Passenger
    participant Web as Web App
    participant Core as Core Service
    participant DB as PostgreSQL (core_db)

    Passenger->>Web: Open line detail page
    Web->>Core: GET /api/v1/lines/{id}
    Core->>DB: SELECT line + stops
    Core->>DB: SELECT ACTIVE disruptions WHERE line_id = {id} OR stop_ids @> ...
    Core->>Core: Compute operationalState (precedence: CANCELLED > DIVERTED > DELAYED > NORMAL)
    Core-->>Web: 200 OK { line, operationalState: "DELAYED" }
    Web-->>Passenger: Display line with DELAYED badge
```

## Risks / Trade-offs

- **[Risk]**: Query-time state computation adds latency to consultation endpoints.
  → **Mitigation**: Disruption queries are indexed by `status` and `line_id`/`planned_trip_id`. Pilot scale is small (~20 lines). Add caching (5-min TTL) at service layer if metrics show degradation.

- **[Risk]**: Period-bounded disruptions require a "reference time" for evaluation. Using server time (`Instant.now()`) is correct for real-time queries but may confuse tests.
  → **Mitigation**: Accept an optional `referenceTime` query parameter on consultation endpoints for testability; default to server time.

- **[Risk]**: JSONB `stop_ids` array makes querying "disruptions affecting stop X" require a GIN index.
  → **Mitigation**: Add GIN index on `stop_ids` column in the Flyway migration.

- **[Risk]**: Staff-only enforcement relies on JWT role claim; if JWT is tampered, server must verify against DB.
  → **Mitigation**: Existing `JwtAuthenticationFilter` already validates token against DB (`token_version`). Add role check in `SecurityConfig` matchers AND in `DisruptionService` for defense in depth.

## Migration Plan

1. **Database**: Create Flyway migration `V13__create_disruptions_table.sql` with the `disruptions` table, enums, indexes (including GIN on `stop_ids`), and CHECK constraints.
2. **Backend**: Add `Disruption` entity, `DisruptionType`/`DisruptionScope`/`DisruptionStatus` enums, `DisruptionRepository`, `DisruptionService`, `DisruptionController`, DTOs. Extend existing line/stop/schedule/trip services to compute `operationalState`. Update `SecurityConfig` to protect write endpoints. Update `GlobalExceptionHandler` with `DISRUPTION_NOT_FOUND`.
3. **Gateway**: Configure Nginx routes for `/api/v1/disruptions/**` to Core Service.
4. **Frontend**: Add disruption types/schemas, `disruptionApi.ts`, TanStack Query hooks, staff disruption management pages (`/staff/disruptions`, `/staff/disruptions/new`, `/staff/disruptions/{id}/edit`), and `operationalState` badges on passenger views. Add `ProtectedRoute` for staff routes. Add staff nav link.
5. **Testing**: Unit tests for entities/services/controllers, integration tests with MockMvc + Testcontainers, Vitest component tests, Playwright E2E tests.

Rollback: Flyway migrations are version-controlled. Service deployments roll back via CI/CD pipeline. Frontend routes can be hidden by removing the nav link.

## Open Questions

- Should the `GET /api/v1/disruptions` list endpoint support pagination? **No pagination initially** — pilot scale has few disruptions. Can be added if needed.
- Should passengers see the disruption `message` text, or only the state? **Yes, show both** — the message provides useful context (e.g., "Diverted via Oak Street").
- Should `operationalState` be exposed on schedule/trip list endpoints or only on detail endpoints? **Both** — include on all consultation responses for consistency.
