# network-consultation Specification

## Purpose

Enables passengers to consult the MetroIsJustABus transit network, including bus lines, stops, schedules, and planned trips for journey planning. This feature addresses RF-001 through RF-006 and RF-012 from REQ/REQUISITOS.md.

The project statement explicitly requires: _"Passengers should be able to consult the network, lines, stops, schedules, and scheduled trips."_ (Technical Description, p. 7).

## Requirements

### Requirement: Consult all bus lines (RF-001)

The system SHALL provide an endpoint to retrieve all bus lines in the network.

#### Scenario: Retrieve all lines
- **WHEN** an unauthenticated passenger requests all bus lines
- **THEN** the system returns a list of all lines with their identifiers and names

#### Scenario: Empty network returns empty list
- **WHEN** there are no bus lines in the system
- **THEN** the system returns an empty list

---

### Requirement: Consult specific line details (RF-001, RF-003)

The system SHALL provide an endpoint to retrieve a specific line by its identifier with its ordered sequence of stops.

#### Scenario: Retrieve line by ID
- **WHEN** an unauthenticated passenger requests a specific line by ID
- **THEN** the system returns the line details including its ordered list of stop identifiers

#### Scenario: Line not found
- **WHEN** a passenger requests a non-existent line ID
- **THEN** the system returns HTTP 404 with error code LINE_NOT_FOUND

---

### Requirement: Consult all stops (RF-002)

The system SHALL provide an endpoint to retrieve all stops in the network.

#### Scenario: Retrieve all stops
- **WHEN** an unauthenticated passenger requests all stops
- **THEN** the system returns a list of all stops with their identifiers, names, and locations

#### Scenario: Empty stops list
- **WHEN** there are no stops in the system
- **THEN** the system returns an empty list

---

### Requirement: Consult specific stop details (RF-002)

The system SHALL provide an endpoint to retrieve a specific stop by its identifier with the list of lines that serve it.

#### Scenario: Retrieve stop by ID
- **WHEN** an unauthenticated passenger requests a specific stop by ID
- **THEN** the system returns the stop details including its identifier, name, location, and list of line identifiers

#### Scenario: Stop not found
- **WHEN** a passenger requests a non-existent stop ID
- **THEN** the system returns HTTP 404 with error code STOP_NOT_FOUND

---

### Requirement: Ordered stop sequence preservation (RF-003)

Each line SHALL maintain its stops in the correct ordered sequence as defined by the staff.

#### Scenario: Line maintains stop order
- **WHEN** a line has stops configured in a specific order
- **THEN** the line's stop list preserves that exact order in all responses

---

### Requirement: Consult line schedules (RF-004, RF-006)

The system SHALL provide an endpoint to retrieve schedules for a specific line, following the hierarchy: Schedule → Planned Trip → Daily Occurrence.

#### Scenario: Retrieve line schedules
- **WHEN** an unauthenticated passenger requests schedules for a specific line
- **THEN** the system returns the schedules with expected times at each stop

#### Scenario: Line has no schedules
- **WHEN** a line has no schedules configured
- **THEN** the system returns an empty list of schedules

---

### Requirement: Consult planned trips (RF-004, RF-006)

The system SHALL provide an endpoint to retrieve planned trips for a specific line with expected times at each stop.

#### Scenario: Retrieve planned trips for line
- **WHEN** an unauthenticated passenger requests planned trips for a line
- **THEN** the system returns planned trips with expected times at each stop

#### Scenario: No planned trips exist
- **WHEN** there are no planned trips for the requested line
- **THEN** the system returns an empty list

---

### Requirement: Schedule variation by day and conditions (RF-005)

The system SHALL allow schedules to vary by day of the week and operational conditions.

#### Scenario: Different schedules for different days
- **WHEN** schedules are configured for different days of the week
- **THEN** the system returns the appropriate schedule based on the day and operational conditions

#### Scenario: Different schedules for different operational conditions
- **WHEN** schedules are configured for different operational conditions (e.g., normal, weekend, holiday)
- **THEN** the system returns the appropriate schedule based on the operational condition

---

### Requirement: Unauthenticated access (RF-012, AS-19)

The system SHALL allow unauthenticated users to consult network lines, stops, schedules, and planned trips via the web app.

#### Scenario: Access without authentication
- **WHEN** an unauthenticated user requests line, stop, schedule, or trip information
- **THEN** the system returns the requested data without requiring authentication
