# Implementation & Validation Tasks: Network Line and Stop Consultation

**Feature Name:** Network Line and Stop Consultation  
**Directory:** `.ai/sdd/specs/network-consultation/tasks.md`  
**SDLC Phase:** PL6 — Part 4: Task Decomposition (Preparation for PL7)  
**Status:** Initial Tasks (Draft for Team Review)

---

## 1. Task Dependency & Execution Graph

```mermaid
flowchart TD
    subgraph BACKEND["Backend Core Service (Java 21 / Spring Boot 3)"]
        T01["TASK-NET-01: Flyway DB Migration (lines, stops, line_stop_sequence)"]
        T02["TASK-NET-02: JPA Entities (Line, Stop, LineStopSequence)"]
        T03["TASK-NET-03: Repository Interfaces"]
        T04["TASK-NET-04: DTOs (LineDto, StopDto, etc.)"]
        T05["TASK-NET-05: Service Layer (LineService, StopService)"]
        T06["TASK-NET-06: Controller REST Endpoints"]
        T07["TASK-NET-07: Backend Unit & Integration Tests"]
        T11["TASK-NET-11: Flyway DB Migration (schedules, planned_trips)"]
        T12["TASK-NET-12: JPA Entities (Schedule, PlannedTrip)"]
        T13["TASK-NET-13: Schedule DTOs"]
        T14["TASK-NET-14: Schedule Service Layer"]
        T15["TASK-NET-15: Schedule Controller Endpoints"]
        T16["TASK-NET-16: Schedule Backend Tests"]

        T01 --> T02
        T02 --> T03
        T03 --> T05
        T04 --> T05
        T05 --> T06
        T06 --> T07
        T07 --> T11
        T11 --> T12
        T12 --> T13
        T13 --> T14
        T14 --> T15
        T15 --> T16
    end

    subgraph FRONTEND["Frontend Web Application (React 19 + TypeScript)"]
        T08["TASK-NET-08: API Client & TanStack Query Hooks"]
        T09["TASK-NET-09: Network View Components"]
        T17["TASK-NET-17: Schedule API Client & Hooks"]
        T18["TASK-NET-18: Schedule View Components"]

        T06 --> T08
        T08 --> T09
        T15 --> T17
        T16 --> T17
        T17 --> T18
    end

    subgraph SYSTEM["System-Level Validation"]
        T10["TASK-NET-10: End-to-End Playwright Tests"]

        T07 --> T10
        T09 --> T10
        T16 --> T10
        T18 --> T10
    end
```

---

## 2. Detailed Task Specifications

### TASK-NET-01: Flyway Database Migration for Network Tables

- **Type:** Implementation (Database / Backend)
- **Repository Area:** `services/core/src/main/resources/db/migration/`
- **Traceability:** `REQ-NET-01`, `REQ-NET-03`, `REQ-NET-06`, `REQ-NET-07`, `Scenario 1`, `Scenario 2`, `Scenario 3`, `Scenario 4`
- **Dependencies:** None
- **Actionable Description:**
  Create Flyway migration file `V2__create_lines_and_stops_tables.sql` on `core_db` defining:
  - `lines` table (id, name, description, created_at, updated_at)
  - `stops` table (id, name, location JSONB, created_at, updated_at)
  - `line_stop_sequence` join table (id, line_id, stop_id, sequence_order, created_at)
  - Foreign key constraints with CASCADE delete
  - Unique constraints on (line_id, stop_id) and (line_id, sequence_order)
  - Indexes for query performance
- **Verifiable Completion Condition:**
  Database migration runs successfully on PostgreSQL 16 container (`core_db`); tables and constraints verified via `\d lines`, `\d stops`, `\d line_stop_sequence`.

---

### TASK-NET-02: JPA Entity Classes

- **Type:** Implementation (Backend Domain)
- **Repository Area:** `services/core/src/main/java/com/metroisjustabus/core/domain/`
- **Traceability:** `REQ-NET-01`, `REQ-NET-02`, `REQ-NET-03`, `REQ-NET-04`, `REQ-NET-05`, `REQ-NET-06`, `REQ-NET-07`
- **Dependencies:** `TASK-NET-01`
- **Actionable Description:**
  Implement JPA entities matching the database schema from `design.md` Section 2.2:
  - `Line` entity with id, name, description, createdAt, updatedAt, and ordered `stopSequence` list
  - `Stop` entity with id, name, location, createdAt, updatedAt
  - `LineStopSequence` entity with id, line, stop, sequenceOrder, createdAt
  - Proper JPA annotations (@Entity, @Table, @Id, @GeneratedValue, @Column, @ManyToOne, @OneToMany, @OrderBy)
- **Verifiable Completion Condition:**
  Spring Data JPA compiles successfully; entity structure matches database schema.

---

### TASK-NET-03: Spring Data JPA Repository Interfaces

- **Type:** Implementation (Backend Data Access)
- **Repository Area:** `services/core/src/main/java/com/metroisjustabus/core/domain/`
- **Traceability:** `REQ-NET-01`, `REQ-NET-02`, `REQ-NET-03`, `REQ-NET-04`, `REQ-NET-05`
- **Dependencies:** `TASK-NET-02`
- **Actionable Description:**
  Implement Spring Data JPA repositories:
  - `LineRepository` extending `JpaRepository<Line, UUID>` with custom query methods
  - `StopRepository` extending `JpaRepository<Stop, UUID>` with custom query methods
  - Include derived query methods for finding lines by name, stops by name, etc.
- **Verifiable Completion Condition:**
  Repositories compile and Spring Data JPA repository tests verify basic CRUD operations.

---

### TASK-NET-04: Data Transfer Objects (DTOs)

- **Type:** Implementation (API Contracts / Backend)
- **Repository Area:** `services/core/src/main/java/com/metroisjustabus/core/dto/`
- **Traceability:** `REQ-NET-01`, `REQ-NET-02`, `REQ-NET-03`, `REQ-NET-04`, `REQ-NET-05`, `Scenario 1`, `Scenario 2`, `Scenario 3`, `Scenario 4`
- **Dependencies:** None
- **Actionable Description:**
  Implement DTOs as specified in `design.md` Section 2.3:
  - `LineDto` (id, name, description, stopIds)
  - `LineDetailDto` (id, name, description, stops)
  - `StopSummaryDto` (id, name, sequenceOrder)
  - `StopDto` (id, name, location, lineIds)
  - `StopDetailDto` (id, name, location, lines)
  - `LineSummaryDto` (id, name)
  All DTOs use Java records with proper field types.
- **Verifiable Completion Condition:**
  DTO classes compile; serialization tests verify JSON structure matches API contracts.

---

### TASK-NET-05: Service Layer Implementation

- **Type:** Implementation (Business Logic / Backend)
- **Repository Area:** `services/core/src/main/java/com/metroisjustabus/core/service/`
- **Traceability:** `REQ-NET-01`, `REQ-NET-02`, `REQ-NET-03`, `REQ-NET-04`, `REQ-NET-05`, `REQ-NET-06`, `REQ-NET-07`, `Scenario 1`, `Scenario 2`, `Scenario 3`, `Scenario 4`
- **Dependencies:** `TASK-NET-02`, `TASK-NET-03`, `TASK-NET-04`
- **Actionable Description:**
  Implement service classes following `design.md` Section 1 and 4:
  - `LineService` with methods: getAllLines(), getLineById(UUID), getLineDetailById(UUID)
  - `StopService` with methods: getAllStops(), getStopById(UUID), getStopDetailById(UUID)
  - Services use repositories to fetch data and map to DTOs
  - All methods are read-only (no @Transactional write operations)
  - Handle 404 Not Found for non-existent entities
- **Verifiable Completion Condition:**
  Service classes compile; unit tests verify correct data retrieval and DTO mapping.

---

### TASK-NET-06: REST Controller Endpoints

- **Type:** Implementation (API Endpoint / Backend)
- **Repository Area:** `services/core/src/main/java/com/metroisjustabus/core/controller/`
- **Traceability:** `REQ-NET-01`, `REQ-NET-02`, `REQ-NET-03`, `REQ-NET-04`, `REQ-NET-05`, `REQ-NET-06`, `Scenario 1`, `Scenario 2`, `Scenario 3`, `Scenario 4`, `Scenario 5`, `Scenario 6`
- **Dependencies:** `TASK-NET-05`
- **Actionable Description:**
  Create REST controllers exposing endpoints from `design.md` Section 3:
  - `LineController` with:
    - `GET /api/v1/lines` → returns List<LineDto>
    - `GET /api/v1/lines/{lineId}` → returns LineDetailDto or 404
  - `StopController` with:
    - `GET /api/v1/stops` → returns List<StopDto>
    - `GET /api/v1/stops/{stopId}` → returns StopDetailDto or 404
  - Use `@RestController`, `@GetMapping`, `@PathVariable` annotations
  - Return proper HTTP status codes (200, 404)
  - Use global exception handler for error responses
- **Verifiable Completion Condition:**
  Spring MVC tests verify endpoints are reachable and return correct HTTP status codes and response bodies.

---

### TASK-NET-07: Backend Unit & Integration Tests

- **Type:** Validation (Testing / Backend)
- **Repository Area:** `services/core/src/test/java/com/metroisjustabus/core/`
- **Traceability:** `REQ-NET-01` through `REQ-NET-10`, `Scenario 1`, `Scenario 2`, `Scenario 3`, `Scenario 4`, `Scenario 5`, `Scenario 6`
- **Dependencies:** `TASK-NET-06`
- **Actionable Description:**
  Write automated tests using `@SpringBootTest` and `@WebMvcTest` with Testcontainers PostgreSQL:
  1. `getAllLines_returnsAllConfiguredLines()`: asserts HTTP 200, array of LineDto
  2. `getLineById_existingId_returnsLineDetailDto()`: asserts HTTP 200, correct LineDetailDto
  3. `getLineById_nonExistentId_returnsNotFound404()`: asserts HTTP 404, LINE_NOT_FOUND error
  4. `getAllStops_returnsAllConfiguredStops()`: asserts HTTP 200, array of StopDto
  5. `getStopById_existingId_returnsStopDetailDto()`: asserts HTTP 200, correct StopDetailDto
  6. `getStopById_nonExistentId_returnsNotFound404()`: asserts HTTP 404, STOP_NOT_FOUND error
  7. `getLineById_returnsStopsInCorrectOrder()`: asserts stopIds array maintains sequence order
  All tests follow `Method_Scenario_ExpectedResult` naming convention.
- **Verifiable Completion Condition:**
  `mvn test` executes with 100% pass rate on network integration tests.

---

### TASK-NET-08: Frontend API Client & TanStack Query Hooks

- **Type:** Implementation (Frontend Data Layer)
- **Repository Area:** `frontend/src/features/network/`
- **Traceability:** `REQ-NET-01`, `REQ-NET-02`, `REQ-NET-03`, `REQ-NET-04`, `US-NET-01`, `US-NET-02`, `US-NET-03`, `US-NET-04`, `Scenario 1`, `Scenario 2`, `Scenario 3`, `Scenario 4`
- **Dependencies:** `TASK-NET-06`
- **Actionable Description:**
  1. Create typed API client in `networkApi.ts` with functions:
     - `getLines()`: GET `/api/v1/lines` → LineDto[]
     - `getLineById(id)`: GET `/api/v1/lines/{id}` → LineDetailDto
     - `getStops()`: GET `/api/v1/stops` → StopDto[]
     - `getStopById(id)`: GET `/api/v1/stops/{id}` → StopDetailDto
  2. Implement TanStack Query hooks:
     - `useLines()`: fetches all lines
     - `useLine(id)`: fetches specific line with detail
     - `useStops()`: fetches all stops
     - `useStop(id)`: fetches specific stop with detail
  3. Handle error responses (404) gracefully
  4. Write unit tests for API client and hooks
- **Verifiable Completion Condition:**
  `npm run test:unit` passes 100% on network API client and hook tests.

---

### TASK-NET-09: React Network View Components

- **Type:** Implementation (Frontend UI)
- **Repository Area:** `frontend/src/pages/Network.tsx`, `frontend/src/features/network/`
- **Traceability:** `REQ-NET-01`, `REQ-NET-02`, `REQ-NET-03`, `REQ-NET-04`, `US-NET-01`, `US-NET-02`, `US-NET-03`, `US-NET-04`, `RNF-012`
- **Dependencies:** `TASK-NET-08`
- **Actionable Description:**
  1. Create network view page (`Network.tsx`) displaying:
     - List of all lines with basic info
     - Clickable line cards to view details
     - Search/filter functionality for lines and stops
  2. Create `LineDetailView.tsx` showing:
     - Line name and description
     - Ordered list of stops with sequence numbers
     - Visual representation of the route
  3. Create `StopDetailView.tsx` showing:
     - Stop name and location
     - List of lines serving this stop
  4. Use Tailwind CSS + shadcn/ui components
  5. Implement loading and error states
  6. Write component unit tests
- **Verifiable Completion Condition:**
  `npm run test:unit` passes 100% on network view component tests.

---

### TASK-NET-10: End-to-End Acceptance Tests (Playwright)

- **Type:** Validation (System / E2E Testing)
- **Repository Area:** `frontend/e2e/network-consultation.spec.ts`
- **Traceability:** `REQ-NET-01`, `REQ-NET-02`, `REQ-NET-03`, `REQ-NET-04`, `US-NET-01`, `US-NET-02`, `US-NET-03`, `US-NET-04`, `Scenario 1`, `Scenario 2`, `Scenario 3`, `Scenario 4`, `Scenario 5`, `Scenario 6`
- **Dependencies:** `TASK-NET-07`, `TASK-NET-09`, `TASK-NET-16`, `TASK-NET-18`
- **Actionable Description:**
  Implement Playwright E2E test suite running against the containerized stack:
  1. `viewNetwork_unauthenticatedVisitor_loadsLinesList()`: visitor loads `/network`, views line list (Scenario 1)
  2. `viewLineDetails_visitLinePage_displaysOrderedStops()`: visitor clicks line, verifies ordered stops (Scenario 2)
  3. `viewStops_unauthenticatedVisitor_loadsStopsList()`: visitor loads stops, verifies display (Scenario 3)
  4. `viewStopDetails_visitStopPage_displaysServingLines()`: visitor clicks stop, verifies serving lines (Scenario 4)
  5. `viewNonExistentLine_returns404Error()`: visitor navigates to invalid line ID, verifies error (Scenario 5)
  6. `viewNonExistentStop_returns404Error()`: visitor navigates to invalid stop ID, verifies error (Scenario 6)
  7. `viewLineSchedules_visitLinePage_displaysScheduleList()`: visitor views line schedules (REQ-NET-08)
  8. `viewPlannedTrips_visitLinePage_displaysExpectedTimes()`: visitor views planned trips with times (REQ-NET-09)
- **Verifiable Completion Condition:**
  `npx playwright test` passes 100% in headless Chromium and in the CI/CD pipeline.

---

### TASK-NET-11: Flyway Database Migration for Schedule Tables

- **Type:** Implementation (Database / Backend)
- **Repository Area:** `services/core/src/main/resources/db/migration/`
- **Traceability:** `REQ-NET-08`, `REQ-NET-09`, `REQ-NET-10`, `RF-004`, `RF-005`, `RF-006`
- **Dependencies:** `TASK-NET-07`
- **Actionable Description:**
  Create Flyway migration file `V3__create_schedules_tables.sql` on `core_db` defining:
  - `schedules` table (id, line_id, day_of_week, operational_condition, created_at)
  - `planned_trips` table (id, schedule_id, departure_time, created_at)
  - Foreign key constraints with CASCADE delete
  - Indexes for query performance on line_id and schedule_id
- **Verifiable Completion Condition:**
  Database migration runs successfully; tables and constraints verified via `\d schedules`, `\d planned_trips`.

---

### TASK-NET-12: JPA Entity Classes for Schedules

- **Type:** Implementation (Backend Domain)
- **Repository Area:** `services/core/src/main/java/com/metroisjustabus/core/domain/`
- **Traceability:** `REQ-NET-08`, `REQ-NET-09`, `REQ-NET-10`, `RF-004`, `RF-005`, `RF-006`
- **Dependencies:** `TASK-NET-11`
- **Actionable Description:**
  Implement JPA entities matching the schedule database schema:
  - `Schedule` entity with id, line, dayOfWeek (enum), operationalCondition, createdAt
  - `PlannedTrip` entity with id, schedule, departureTime, createdAt
  - Proper JPA annotations and relationships
- **Verifiable Completion Condition:**
  Spring Data JPA compiles successfully; entity structure matches database schema.

---

### TASK-NET-13: Schedule Data Transfer Objects (DTOs)

- **Type:** Implementation (API Contracts / Backend)
- **Repository Area:** `services/core/src/main/java/com/metroisjustabus/core/dto/`
- **Traceability:** `REQ-NET-08`, `REQ-NET-09`, `REQ-NET-10`, `RF-004`, `RF-005`
- **Dependencies:** `TASK-NET-12`
- **Actionable Description:**
  Implement DTOs for schedule data:
  - `ScheduleDto` (id, lineId, dayOfWeek, operationalCondition, plannedTripIds)
  - `ScheduleDetailDto` (id, lineId, dayOfWeek, operationalCondition, plannedTrips)
  - `PlannedTripDto` (id, scheduleId, departureTime)
  - `PlannedTripDetailDto` (id, scheduleId, departureTime, lineId, stopTimes)
- **Verifiable Completion Condition:**
  DTO classes compile; serialization tests verify JSON structure.

---

### TASK-NET-14: Schedule Service Layer

- **Type:** Implementation (Business Logic / Backend)
- **Repository Area:** `services/core/src/main/java/com/metroisjustabus/core/service/`
- **Traceability:** `REQ-NET-08`, `REQ-NET-09`, `REQ-NET-10`, `RF-004`, `RF-005`
- **Dependencies:** `TASK-NET-12`, `TASK-NET-13`
- **Actionable Description:**
  Implement service class for schedule operations:
  - `ScheduleService` with methods: getSchedulesByLineId(UUID), getScheduleById(UUID), getPlannedTripsByLineId(UUID)
  - Filter schedules by day of week and operational condition (REQ-NET-10)
  - Map entities to DTOs with expected times at each stop (REQ-NET-09)
- **Verifiable Completion Condition:**
  Service classes compile; unit tests verify correct data retrieval and filtering.

---

### TASK-NET-15: Schedule REST Controller Endpoints

- **Type:** Implementation (API Endpoint / Backend)
- **Repository Area:** `services/core/src/main/java/com/metroisjustabus/core/controller/`
- **Traceability:** `REQ-NET-08`, `REQ-NET-09`, `REQ-NET-10`, `RF-004`, `RF-005`
- **Dependencies:** `TASK-NET-14`
- **Actionable Description:**
  Add schedule endpoints to `LineController` or new `ScheduleController`:
  - `GET /api/v1/lines/{lineId}/schedules` → returns List<ScheduleDto>
  - `GET /api/v1/schedules/{scheduleId}` → returns ScheduleDetailDto or 404
  - `GET /api/v1/lines/{lineId}/trips` → returns List<PlannedTripDetailDto>
  - Return proper HTTP status codes (200, 404)
- **Verifiable Completion Condition:**
  Spring MVC tests verify endpoints are reachable and return correct responses.

---

### TASK-NET-16: Schedule Backend Unit & Integration Tests

- **Type:** Validation (Testing / Backend)
- **Repository Area:** `services/core/src/test/java/com/metroisjustabus/core/`
- **Traceability:** `REQ-NET-08`, `REQ-NET-09`, `REQ-NET-10`, `RF-004`, `RF-005`, `RF-006`
- **Dependencies:** `TASK-NET-15`
- **Actionable Description:**
  Write automated tests for schedule functionality:
  1. `getSchedulesByLineId_existingLine_returnsScheduleList()`: asserts HTTP 200, array of ScheduleDto
  2. `getSchedulesByLineId_filtersByDayOfWeek()`: verifies filtering by day (REQ-NET-10)
  3. `getScheduleById_existingId_returnsScheduleDetail()`: asserts HTTP 200, correct ScheduleDetailDto
  4. `getScheduleById_nonExistentId_returnsNotFound404()`: asserts HTTP 404
  5. `getPlannedTripsByLineId_returnsTripsWithExpectedTimes()`: verifies departure times included (REQ-NET-09)
  All tests follow `Method_Scenario_ExpectedResult` naming convention.
- **Verifiable Completion Condition:**
  `mvn test` executes with 100% pass rate on schedule tests.

---

### TASK-NET-17: Frontend Schedule API Client & TanStack Query Hooks

- **Type:** Implementation (Frontend Data Layer)
- **Repository Area:** `frontend/src/features/network/`
- **Traceability:** `REQ-NET-08`, `REQ-NET-09`, `REQ-NET-10`, `RF-004`, `US-NET-04`
- **Dependencies:** `TASK-NET-15`
- **Actionable Description:**
  1. Extend API client in `networkApi.ts` with schedule functions:
     - `getSchedulesByLine(lineId)`: GET `/api/v1/lines/{lineId}/schedules`
     - `getPlannedTripsByLine(lineId)`: GET `/api/v1/lines/{lineId}/trips`
  2. Implement TanStack Query hooks:
     - `useSchedulesByLine(lineId)`: fetches schedules for a line
     - `usePlannedTripsByLine(lineId)`: fetches planned trips with times
  3. Handle filtering by day of week in the frontend
  4. Write unit tests
- **Verifiable Completion Condition:**
  `npm run test:unit` passes 100% on schedule API client and hook tests.

---

### TASK-NET-18: React Schedule View Components

- **Type:** Implementation (Frontend UI)
- **Repository Area:** `frontend/src/features/network/`
- **Traceability:** `REQ-NET-08`, `REQ-NET-09`, `REQ-NET-10`, `RF-004`, `US-NET-04`, `RNF-012`
- **Dependencies:** `TASK-NET-17`
- **Actionable Description:**
  1. Extend line detail view to display:
     - Schedule list for the line
     - Planned trips with departure times
     - Filter by day of week
  2. Create `ScheduleList.tsx` component
  3. Create `TripList.tsx` component showing expected times at each stop
  4. Use existing Tailwind CSS + shadcn/ui components
  5. Write component unit tests
- **Verifiable Completion Condition:**
  `npm run test:unit` passes 100% on schedule view component tests.

---

## 3. Explicitly Deferred / Blocked Tasks (Out of Scope for MVP)

| Deferred Item | Reason | Status |
|---|---|---|
| **Pagination** | Pilot scale (~20 lines, ~300 stops) doesn't require pagination; can be added if needed | **Deferred** (see Open Questions in requirements.md) |
| **Geographic Search (radius)** | Requires geospatial indexing and more complex queries; not in MVP scope | **Deferred** to post-MVP |
| **Real-time Updates (WebSockets)** | Disruptions are manual (AS-04); real-time not required for consultation | **Out of Scope** per AS-04 |
| **Schedule Modifications by Passengers** | Staff-only per RF-048; passengers cannot modify network data | **Out of Scope** per RF-048 |
