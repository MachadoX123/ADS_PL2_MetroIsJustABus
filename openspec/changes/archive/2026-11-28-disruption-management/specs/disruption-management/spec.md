# Delta Specification: Disruption Management

## Purpose

Enables operational staff to register, update, and resolve disruptions affecting the transit network, and ensures passengers see the current operational state (normal, delayed, cancelled, diverted) of affected lines, stops, schedules, and daily occurrences. This capability addresses RF-007, RF-008, RF-009, RF-011, RF-013, and RF-051 from REQ/REQUISITOS.md.

## ADDED Requirements

### Requirement: Staff can register disruptions (RF-007)

The system SHALL allow authenticated staff users to register a disruption specifying its type (DELAY, CANCELLATION, DIVERSION, OTHER), a human-readable message, and a scope that targets a complete line, individual stops, particular planned trips, or a period of operation.

#### Scenario: Staff registers a line-wide delay disruption
- **WHEN** an authenticated staff user submits a POST to `/api/v1/disruptions` with type `DELAY`, scope `LINE`, a valid line ID, message "Heavy traffic on main avenue", and no period restriction
- **THEN** the system returns HTTP 201 Created with the created disruption including a unique ID, status `ACTIVE`, and the submitted fields

#### Scenario: Staff registers a stop-specific cancellation
- **WHEN** an authenticated staff user submits a POST to `/api/v1/disruptions` with type `CANCELLATION`, scope `STOPS`, a list of stop IDs, and message "Stop closed for construction"
- **THEN** the system returns HTTP 201 Created with the disruption targeting those stops

#### Scenario: Staff registers a trip-specific diversion with a period
- **WHEN** an authenticated staff user submits a POST to `/api/v1/disruptions` with type `DIVERSION`, scope `TRIPS`, a planned trip ID, a start datetime, an end datetime, and message "Diverted via alternate route"
- **THEN** the system returns HTTP 201 Created with the disruption including the operational period

#### Scenario: Non-staff user attempts to register a disruption
- **WHEN** an authenticated passenger (role `passenger`) submits a POST to `/api/v1/disruptions`
- **THEN** the system returns HTTP 403 Forbidden with error code `FORBIDDEN`

#### Scenario: Unauthenticated user attempts to register a disruption
- **WHEN** an unauthenticated user submits a POST to `/api/v1/disruptions`
- **THEN** the system returns HTTP 401 Unauthorized with error code `UNAUTHORIZED`

#### Scenario: Invalid disruption type rejected
- **WHEN** a staff user submits a POST to `/api/v1/disruptions` with an unrecognized type value
- **THEN** the system returns HTTP 400 Bad Request with error code `VALIDATION_ERROR`

---

### Requirement: Disruption scope supports line, stops, trips, and periods (RF-008)

The system SHALL support disruption scopes of type `LINE` (affecting a complete line), `STOPS` (affecting individual stops), `TRIPS` (affecting particular planned trips), and `PERIOD` (affecting a time range), where a disruption MAY combine a target scope with an optional operational period defined by start and end datetimes.

#### Scenario: Line-scope disruption applies to all trips on the line
- **WHEN** a disruption with scope `LINE` and type `DELAY` is ACTIVE for a given line
- **THEN** all planned trips on that line are considered affected within the disruption's period (or indefinitely if no period is set)

#### Scenario: Stops-scope disruption applies only to listed stops
- **WHEN** a disruption with scope `STOPS` lists stops A and B
- **THEN** only daily occurrences at stops A and B are considered affected; other stops on the same line are not

#### Scenario: Period-bounded disruption expires outside its window
- **WHEN** a disruption has a start datetime of 2026-11-24T08:00:00Z and end datetime of 2026-11-24T12:00:00Z
- **THEN** the disruption is considered ACTIVE only for queries whose reference time falls within that window

---

### Requirement: Staff can update and resolve disruptions (RF-009)

The system SHALL allow authenticated staff users to update the message, scope, or period of an ACTIVE disruption via `PATCH /api/v1/disruptions/{id}`, and to resolve a disruption via `POST /api/v1/disruptions/{id}/resolve`, which transitions its status from `ACTIVE` to `RESOLVED`.

#### Scenario: Staff updates a disruption message
- **WHEN** an authenticated staff user submits a PATCH to `/api/v1/disruptions/{id}` with a new message
- **THEN** the system returns HTTP 200 OK with the updated disruption retaining its ACTIVE status

#### Scenario: Staff resolves an active disruption
- **WHEN** an authenticated staff user submits a POST to `/api/v1/disruptions/{id}/resolve` for an ACTIVE disruption
- **THEN** the system returns HTTP 200 OK with the disruption's status set to `RESOLVED` and a `resolvedAt` timestamp

#### Scenario: Resolving an already-resolved disruption is idempotent
- **WHEN** a staff user submits a POST to `/api/v1/disruptions/{id}/resolve` for a disruption already in RESOLVED state
- **THEN** the system returns HTTP 200 OK with the disruption unchanged

#### Scenario: Non-staff user attempts to resolve a disruption
- **WHEN** an authenticated passenger submits a POST to `/api/v1/disruptions/{id}/resolve`
- **THEN** the system returns HTTP 403 Forbidden

#### Scenario: Update non-existent disruption returns 404
- **WHEN** a staff user submits a PATCH to `/api/v1/disruptions/{nonExistentId}`
- **THEN** the system returns HTTP 404 Not Found with error code `DISRUPTION_NOT_FOUND`

---

### Requirement: Staff can list and query disruptions (RF-009, RF-051)

The system SHALL allow authenticated staff users to list all disruptions (optionally filtered by status ACTIVE/RESOLVED) via `GET /api/v1/disruptions`, and to retrieve a single disruption by ID via `GET /api/v1/disruptions/{id}`.

#### Scenario: Staff lists all active disruptions
- **WHEN** an authenticated staff user requests `GET /api/v1/disruptions?status=ACTIVE`
- **THEN** the system returns HTTP 200 OK with a list of all disruptions whose status is ACTIVE

#### Scenario: Staff lists all disruptions regardless of status
- **WHEN** an authenticated staff user requests `GET /api/v1/disruptions`
- **THEN** the system returns HTTP 200 OK with a list of all disruptions (both ACTIVE and RESOLVED)

#### Scenario: Staff retrieves a single disruption
- **WHEN** an authenticated staff user requests `GET /api/v1/disruptions/{id}` for an existing disruption
- **THEN** the system returns HTTP 200 OK with the full disruption details

#### Scenario: Passenger can query active disruptions (read-only)
- **WHEN** an unauthenticated passenger requests `GET /api/v1/disruptions?status=ACTIVE`
- **THEN** the system returns HTTP 200 OK with the list of ACTIVE disruptions (public read access per AS-19)

---

### Requirement: Active disruptions are reflected in passenger-facing information (RF-011)

The system SHALL include disruption-derived state information in the responses of line, stop, schedule, and trip consultation endpoints. Specifically, each line, stop, schedule, and planned trip response SHALL include an `operationalState` field whose value is computed from ACTIVE disruptions affecting that resource.

#### Scenario: Line with active delay disruption shows DELAYED state
- **WHEN** an ACTIVE disruption of type `DELAY` with scope `LINE` affects line L
- **THEN** `GET /api/v1/lines/{L}` returns the line with `operationalState: "DELAYED"`

#### Scenario: Line with active cancellation shows CANCELLED state
- **WHEN** an ACTIVE disruption of type `CANCELLATION` with scope `LINE` affects line L
- **THEN** `GET /api/v1/lines/{L}` returns the line with `operationalState: "CANCELLED"`

#### Scenario: Stop with active diversion shows DIVERTED state
- **WHEN** an ACTIVE disruption of type `DIVERSION` with scope `STOPS` includes stop S
- **THEN** `GET /api/v1/stops/{S}` returns the stop with `operationalState: "DIVERTED"`

#### Scenario: Resource with no active disruptions shows NORMAL state
- **WHEN** no ACTIVE disruptions affect a given line, stop, schedule, or trip
- **THEN** the corresponding consultation response includes `operationalState: "NORMAL"`

---

### Requirement: Passenger queries show current state of affected daily occurrences (RF-013)

The system SHALL compute and expose the current operational state (NORMAL, DELAYED, CANCELLED, DIVERTED) of each daily occurrence of a planned trip, based on ACTIVE disruptions that affect the trip, its line, or its stops, considering the disruption's period if defined.

#### Scenario: Daily occurrence of a delayed trip shows DELAYED
- **WHEN** a planned trip T on line L has an ACTIVE disruption of type `DELAY` with scope `LINE` or `TRIPS` covering T, and a passenger queries the schedule containing T for the current date
- **THEN** the daily occurrence of T in the response includes `operationalState: "DELAYED"`

#### Scenario: Daily occurrence of a cancelled trip shows CANCELLED
- **WHEN** an ACTIVE disruption of type `CANCELLATION` affects planned trip T
- **THEN** the daily occurrence of T includes `operationalState: "CANCELLED"`

#### Scenario: Daily occurrence outside a period-bounded disruption shows NORMAL
- **WHEN** a disruption has a period that does not include the queried date
- **THEN** the daily occurrence for that date includes `operationalState: "NORMAL"`

#### Scenario: Stop-level disruption affects only occurrences at that stop
- **WHEN** an ACTIVE disruption of type `DIVERSION` with scope `STOPS` targets stop S on line L
- **THEN** daily occurrences at stop S include `operationalState: "DIVERTED"` while occurrences at other stops on line L include `operationalState: "NORMAL"`

---

### Requirement: Disruption state precedence when multiple disruptions apply

When multiple ACTIVE disruptions affect the same resource, the system SHALL compute the operational state using the following precedence: CANCELLED > DIVERTED > DELAYED > NORMAL. A CANCELLATION always takes precedence over other disruption types for the same resource.

#### Scenario: Cancellation takes precedence over delay
- **WHEN** a line has both an ACTIVE `DELAY` disruption and an ACTIVE `CANCELLATION` disruption
- **THEN** the line's `operationalState` is `"CANCELLED"`

#### Scenario: Diversion takes precedence over delay
- **WHEN** a stop has both an ACTIVE `DELAY` and an ACTIVE `DIVERSION` disruption
- **THEN** the stop's `operationalState` is `"DIVERTED"`
