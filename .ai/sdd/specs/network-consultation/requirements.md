# Feature Specification: Network Line and Stop Consultation

**Feature Name:** Network Line and Stop Consultation  
**Directory:** `.ai/sdd/specs/network-consultation/requirements.md`  
**SDLC Phase:** PL6 — Part 2: Specification  
**Status:** Initial Specification (Draft for Team Review)

---

## 1. Feature Overview & Scope

The **Network Line and Stop Consultation** feature provides the foundational capability for passengers to explore the MetroIsJustABus transit network. This feature enables users, whether authenticated or not, to:

- Browse all available bus lines in the network
- View detailed information about specific lines including their ordered sequence of stops
- Search and discover stops and identify which lines serve each stop
- Consult schedules and planned trips with expected arrival times at each stop

This read-only feature forms the basis for passenger journey planning and is accessible without requiring an account, aligning with the principle that public network information should be freely available (AS-19).

---

## 2. Traceability to Project Statement

This feature is grounded in the following requirements from the official project description (`Automated_Software_Development_Project_Complete.v1.0.pdf`) and the project requirements baseline (`REQ/REQUISITOS.md`):

| Source Document | Section / ID | Project Statement Quote / Requirement |
|---|---|---|
| Project Statement (p. 7) | Technical Description | _"Passengers should be able to consult the network, lines, stops, schedules, and scheduled trips."_ |
| Project Statement (p. 7) | Technical Description | _"A line defines an ordered sequence of stops."_ |
| Project Statement (p. 7) | Technical Description | _"schedules, which define the trips planned for each line and the expected times at which those trips serve each stop"_ |
| Project Statement (p. 7) | Technical Description | _"Schedules may vary according to the day of the week or other operational conditions."_ |
| Project Statement (p. 7) | Application and Architecture | _"A passenger-facing web application;"_ |
| `REQ/REQUISITOS.md` | `RF-001` | O sistema deve permitir consultar as linhas da rede. |
| `REQ/REQUISITOS.md` | `RF-002` | O sistema deve permitir consultar as paragens da rede, incluindo as linhas que as servem. |
| `REQ/REQUISITOS.md` | `RF-003` | Cada linha deve definir uma sequencia ordenada de paragens, apresentada pela ordem correta. |
| `REQ/REQUISITOS.md` | `RF-004` | O sistema deve permitir consultar os horarios e as viagens planeadas de cada linha, com as horas esperadas em cada paragem. |
| `REQ/REQUISITOS.md` | `RF-005` | Os horarios devem poder variar por dia da semana ou outras condicoes operacionais. |
| `REQ/REQUISITOS.md` | `RF-006` | O modelo de horarios deve seguir a hierarquia Horario (template) -> Viagem planeada -> Ocorrencia diaria (instancia com data). |
| `REQ/REQUISITOS.md` | `RF-012` | A web app deve permitir ao passageiro (com ou sem conta) consultar rede, linhas, paragens, horarios e viagens. |
| `REQ/REQUISITOS.md` | `AS-21` | A rede (linhas e paragens) e relativamente estavel; os horarios podem variar por dia da semana ou condicoes operacionais.

---

## 3. User Stories

### US-NET-01: Consult Available Lines

**As an** unauthenticated passenger,  
**I want to** retrieve the list of all available bus lines in the network,  
**So that I can** see what transportation options are available.

### US-NET-02: View Line Details and Stops

**As an** unauthenticated passenger,  
**I want to** view the details of a specific line including its ordered sequence of stops,  
**So that I can** plan my journey and understand the route.

### US-NET-03: Find Stops and Serving Lines

**As an** unauthenticated passenger,  
**I want to** search for stops and see which lines serve each stop,  
**So that I can** identify connection points and plan transfers.

### US-NET-04: Consult Line Schedules

**As an** unauthenticated passenger,  
**I want to** view the schedules and planned trips for a line with expected times at each stop,  
**So that I can** know when buses will arrive at specific stops.

---

## 4. Functional Requirements

| ID | Requirement Description | Priority |
|---|---|---|
| **REQ-NET-01** | The system shall provide an endpoint to retrieve all bus lines in the network. | **Must** |
| **REQ-NET-02** | The system shall provide an endpoint to retrieve a specific line by its identifier. | **Must** |
| **REQ-NET-03** | Each line response shall include its unique identifier, name/designation, and ordered sequence of stop references. | **Must** |
| **REQ-NET-04** | The system shall provide an endpoint to retrieve all stops in the network. | **Must** |
| **REQ-NET-05** | The system shall provide an endpoint to retrieve a specific stop by its identifier. | **Must** |
| **REQ-NET-06** | Each stop response shall include its unique identifier, name, location, and the list of line identifiers that serve it. | **Must** |
| **REQ-NET-07** | The system shall maintain the correct order of stops in a line as defined by the staff. | **Must** |
| **REQ-NET-08** | The system shall provide an endpoint to retrieve schedules for a specific line. | **Must** |
| **REQ-NET-09** | The system shall provide an endpoint to retrieve planned trips for a specific line with expected times at each stop. | **Must** |
| **REQ-NET-10** | The system shall allow schedules to vary by day of the week and operational conditions. | **Must** |

---

## 5. Relevant Constraints & Conventions

1. **API Conventions (`.ai/steering/conventions.md`):**
   - Route path: `GET /api/v1/lines` for listing lines, `GET /api/v1/lines/{lineId}` for specific line.
   - Route path: `GET /api/v1/stops` for listing stops, `GET /api/v1/stops/{stopId}` for specific stop.
   - Route path: `GET /api/v1/lines/{lineId}/schedules` for line schedules.
   - Standardized error format on validation or business rule failures:
     ```json
     {
       "error": {
         "code": "LINE_NOT_FOUND",
         "message": "The requested line does not exist."
       }
     }
     ```
   - HTTP Status codes: `200` (OK), `400` (Validation), `404` (Not Found).

2. **Database Conventions (`.ai/steering/conventions.md`):**
   - Table names: `lines` and `stops` (plural snake_case).
   - Standard columns: `id` (UUID), `created_at`, `updated_at` for both tables.
   - Relationship: `lines` has ordered list of `stop_id` references.

3. **Architecture & Tech Stack (`.ai/steering/tech-stack.md`):**
   - **Backend:** Core Service implemented in Java 21 (Spring Boot 3) with Spring Data JPA.
   - **Database:** PostgreSQL (`core_db`).
   - **Frontend:** React 19 + TypeScript (Vite) with client-side rendering.
   - **Ingress:** API Gateway (Nginx) routing `/api/v1/lines/*` and `/api/v1/stops/*` to Core Service.

4. **Scope Principles (`.ai/steering/principles.md`):**
   - _"If you are uncertain whether something is in scope, it is not."_
   - Real-time GPS tracking is **out of scope** (per AS-04: disruptions are manual).
   - Schedule modifications by passengers are **out of scope** (staff-only per RF-048).

---

## 6. Verifiable Acceptance Scenarios (Gherkin)

### Scenario 1: Retrieve all bus lines

```gherkin
Scenario: Unauthenticated passenger retrieves all bus lines
  Given the system has at least one bus line configured
  When a visitor sends a GET request to "/api/v1/lines"
  Then the response status code is 200
  And the response body contains an array of line objects
  And each line object contains "id", "name", and "stopIds" fields
```

### Scenario 2: Retrieve a specific line with its ordered stops

```gherkin
Scenario: Unauthenticated passenger retrieves a specific line
  Given a bus line exists with id "line-123" and ordered stops ["stop-a", "stop-b", "stop-c"]
  When a visitor sends a GET request to "/api/v1/lines/line-123"
  Then the response status code is 200
  And the response body contains the line with id "line-123"
  And the stopIds array maintains the order ["stop-a", "stop-b", "stop-c"]
```

### Scenario 3: Retrieve all stops with serving lines

```gherkin
Scenario: Unauthenticated passenger retrieves all stops
  Given the system has at least one stop configured
  When a visitor sends a GET request to "/api/v1/stops"
  Then the response status code is 200
  And the response body contains an array of stop objects
  And each stop object contains "id", "name", and "lineIds" fields
```

### Scenario 4: Retrieve a specific stop with serving lines

```gherkin
Scenario: Unauthenticated passenger retrieves a specific stop
  Given a stop exists with id "stop-x" served by lines ["line-1", "line-2"]
  When a visitor sends a GET request to "/api/v1/stops/stop-x"
  Then the response status code is 200
  And the response body contains the stop with id "stop-x"
  And the lineIds array contains ["line-1", "line-2"]
```

### Scenario 5: Line not found returns 404

```gherkin
Scenario: Requesting a non-existent line returns 404
  Given no line exists with id "non-existent-id"
  When a visitor sends a GET request to "/api/v1/lines/non-existent-id"
  Then the response status code is 404
  And the response body contains error code "LINE_NOT_FOUND"
```

### Scenario 6: Stop not found returns 404

```gherkin
Scenario: Requesting a non-existent stop returns 404
  Given no stop exists with id "non-existent-id"
  When a visitor sends a GET request to "/api/v1/stops/non-existent-id"
  Then the response status code is 404
  And the response body contains error code "STOP_NOT_FOUND"
```

---

## 7. Explicit Assumptions and Decisions

- **[DEC-NET-01] Public Access:** Network consultation endpoints are accessible to unauthenticated users (per AS-19).
- **[DEC-NET-02] Read-Only Operations:** All network consultation operations are read-only; no mutations through these endpoints.
- **[DEC-NET-03] Order Preservation:** The ordered sequence of stops in a line is strictly maintained and cannot be modified through consultation endpoints.
- **[DEC-NET-04] Staff Management:** Line and stop creation, modification, and deletion are handled separately through staff endpoints (RF-048).

---

## 8. Open Questions

1. _Pagination:_ Should line and stop lists support pagination for large networks, or is the pilot scale (~20 lines, ~300 stops) sufficient for full responses?

