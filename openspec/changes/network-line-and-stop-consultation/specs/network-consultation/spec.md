# Spec Delta

## Purpose

Enables passengers to consult the MetroIsJustABus transit network, including bus lines, stops, and their relationships for journey planning.

## ADDED Requirements

### Requirement: Consult all bus lines
The system SHALL provide an endpoint to retrieve all bus lines in the network.

#### Scenario: Retrieve all lines
- **WHEN** an unauthenticated passenger requests all bus lines
- **THEN** the system returns a list of all lines with their identifiers and names

#### Scenario: Empty network returns empty list
- **WHEN** there are no bus lines in the system
- **THEN** the system returns an empty list

### Requirement: Consult specific line details
The system SHALL provide an endpoint to retrieve a specific line by its identifier with its ordered sequence of stops.

#### Scenario: Retrieve line by ID
- **WHEN** an unauthenticated passenger requests a specific line by ID
- **THEN** the system returns the line details including its ordered list of stop identifiers

#### Scenario: Line not found
- **WHEN** a passenger requests a non-existent line ID
- **THEN** the system returns HTTP 404 with error code LINE_NOT_FOUND

### Requirement: Consult all stops
The system SHALL provide an endpoint to retrieve all stops in the network.

#### Scenario: Retrieve all stops
- **WHEN** an unauthenticated passenger requests all stops
- **THEN** the system returns a list of all stops with their identifiers, names, and locations

#### Scenario: Empty stops list
- **WHEN** there are no stops in the system
- **THEN** the system returns an empty list

### Requirement: Consult specific stop details
The system SHALL provide an endpoint to retrieve a specific stop by its identifier with the list of lines that serve it.

#### Scenario: Retrieve stop by ID
- **WHEN** an unauthenticated passenger requests a specific stop by ID
- **THEN** the system returns the stop details including its identifier, name, location, and list of line identifiers

#### Scenario: Stop not found
- **WHEN** a passenger requests a non-existent stop ID
- **THEN** the system returns HTTP 404 with error code STOP_NOT_FOUND

### Requirement: Ordered stop sequence preservation
Each line SHALL maintain its stops in the correct ordered sequence as defined by the staff.

#### Scenario: Line maintains stop order
- **WHEN** a line has stops configured in a specific order
- **THEN** the line's stop list preserves that exact order in all responses

### Requirement: Unauthenticated access
The system SHALL allow unauthenticated users to consult network lines and stops.

#### Scenario: Access without authentication
- **WHEN** an unauthenticated user requests line or stop information
- **THEN** the system returns the requested data without requiring authentication
