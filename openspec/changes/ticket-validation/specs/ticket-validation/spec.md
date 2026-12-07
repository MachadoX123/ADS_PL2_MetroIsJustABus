# Spec Delta: Ticket Validation

## Purpose

Define boarding validation for issued tickets, including the dated trip and eligibility rules, replay of accepted requests, the validator simulator and the accepted event used by Core for occupancy.

## ADDED Requirements

### Requirement: Staff can validate a ticket for a scheduled trip (RF-027)
The system SHALL accept validation requests from authenticated staff and resolve a dated occurrence using the planned trip and the local date of its scheduled departure. A new attempt SHALL require an active line and schedule, a matching timetable weekday and usable scheduled times.

- **Priority** — Must. **Traceability** — RF-005, RF-027, RNF-009, AS-09.

#### Scenario: Anonymous or passenger request
- **WHEN** a caller without authentication or with a passenger role submits a validation
- **THEN** the system returns `401` or `403` respectively and records no acceptance

#### Scenario: Trip does not operate on the requested date
- **WHEN** staff request a validation for a date outside the active schedule or for an inactive line or schedule
- **THEN** the system returns `TRIP_NOT_SCHEDULED` and creates no occurrence or accepted validation for that request

#### Scenario: A scheduled trip crosses midnight
- **WHEN** staff select the departure service date for a trip with scheduled stops on either side of midnight
- **THEN** Core returns the occurrence for that departure date and scheduled instants on the corresponding local dates

### Requirement: Validate the boarding window and ticket eligibility (RF-028)
The system SHALL accept a new attempt only from 15 minutes before scheduled departure through 30 minutes after scheduled arrival, inclusive. The ticket SHALL be unexpired, uncancelled and unexhausted, have journeys remaining where applicable, and have no prior acceptance for the same occurrence.

- **Priority** — Must. **Traceability** — RF-028, AS-09 and the boarding-window decision documented in PR #15.

#### Scenario: Attempt exactly at either boarding-window boundary
- **WHEN** staff validate an otherwise eligible ticket exactly 15 minutes before departure or 30 minutes after arrival
- **THEN** the system accepts the validation

#### Scenario: Attempt outside the boarding window
- **WHEN** staff validate before the window opens or after it closes
- **THEN** the system returns `TRIP_VALIDATION_TOO_EARLY` or `TRIP_VALIDATION_TOO_LATE` without changing the ticket, history or outbox

#### Scenario: Ticket is cancelled, exhausted or expired
- **WHEN** staff attempt to use a ticket in a terminal state, with no remaining journeys, or at or beyond its expiry
- **THEN** the system returns the applicable rejection reason and preserves the ticket

### Requirement: Record acceptances and return rejection reasons (RF-029)
The system SHALL record every acceptance with a stable validation ID, ticket, occurrence, server validation instant and outcome. Each rejected request SHALL return an explainable error.

- **Priority** — Must. **Traceability** — RF-029, RF-055, AS-09.

#### Scenario: New validation is accepted
- **WHEN** staff submit an eligible new validation
- **THEN** the system returns `201` with the validation, ticket and occurrence IDs, timestamp and `ACCEPTED` outcome, and persists one accepted record

#### Scenario: Ticket cannot be found
- **WHEN** staff validate a ticket ID that does not exist for an otherwise valid trip
- **THEN** the system returns `404` with `TICKET_NOT_FOUND`

### Requirement: Replay accepted validations without duplicate use (RF-030)
The system SHALL require an `Idempotency-Key` scoped to the verified operator. It SHALL return the stored result for an accepted key and identical inputs, reject reuse of the key with other inputs, and prevent second acceptance of a ticket on an occurrence under any key.

- **Priority** — Must. **Traceability** — RF-028, RF-030, RNF-007, AS-18.

#### Scenario: Acceptance is retried after the boarding window closes
- **WHEN** the same operator resubmits an accepted key with the same ticket, planned trip and service date after the window closes
- **THEN** the system returns `200` with the original acceptance and leaves ticket balance, validation history and staged events unchanged

#### Scenario: Accepted key is reused for different inputs
- **WHEN** the operator reuses an accepted key with another ticket, planned trip or service date
- **THEN** the system returns `409` with `IDEMPOTENCY_KEY_REUSED`

#### Scenario: Same ticket and occurrence are submitted with a fresh key
- **WHEN** staff submit a new key for a ticket already accepted on that occurrence
- **THEN** the system returns `409` with `TICKET_ALREADY_USED_ON_OCCURRENCE` and consumes no extra journey

#### Scenario: Idempotency key is missing
- **WHEN** staff submit a request without an idempotency key
- **THEN** the system returns `400`

### Requirement: Update ticket state and validity on acceptance (RF-031)
The system SHALL consume one journey on an accepted use of a journey-limited ticket and exhaust it when no journeys remain. It SHALL activate a pass on the first acceptance and preserve its original expiry on later uses. My Tickets SHALL reflect the resulting balance and effective validity.

- **Priority** — Must. **Traceability** — RF-024, RF-025, RF-026, RF-031, AS-07, AS-08.

#### Scenario: First use of a ten-journey ticket
- **WHEN** staff successfully validate a ten-journey ticket with ten journeys remaining
- **THEN** the ticket becomes `ATIVO` with nine journeys remaining

#### Scenario: Last journey is consumed
- **WHEN** staff successfully validate a ticket with one journey remaining
- **THEN** the ticket becomes `ESGOTADO` with zero remaining journeys and My Tickets shows that state and balance

#### Scenario: Daily or monthly pass is first accepted
- **WHEN** an unused daily or monthly pass is accepted
- **THEN** the pass becomes `ATIVO` and validity starts at the accepted instant for 24 hours or 30 fixed days respectively

#### Scenario: Active pass is used on another occurrence
- **WHEN** an active pass is accepted again for an eligible different occurrence
- **THEN** the first-validation instant and expiry stay the same

#### Scenario: A journey ticket has reached its derived deadline
- **WHEN** a journey ticket without a stored expiry reaches 365 fixed days from issuance
- **THEN** the system rejects new validation and My Tickets shows `EXPIRADO` without a state write during the read

### Requirement: Provide a validator simulator (RF-032)
The system SHALL provide a Python CLI that submits the ticket, planned trip, service date and idempotency key to the staff validation API and reports the verdict or failure reason. It SHALL allow the operator to reuse the original key on retry.

- **Priority** — Must. **Traceability** — RF-032, RF-030, RNF-006, RNF-007.

#### Scenario: Simulator reports the validation verdict
- **WHEN** the simulator receives an acceptance or a business rejection
- **THEN** it displays the accepted identifiers or the API rejection reason

#### Scenario: Simulator loses the response
- **WHEN** a response is lost or the service is temporarily unavailable
- **THEN** the simulator exposes the original key and the same inputs can be resubmitted with that key

### Requirement: Preserve ticket state when Core resolution fails (RNF-005)
The system SHALL refuse a new validation when Core cannot resolve its dated occurrence and preserve the ticket, accepted history and event outbox for that request.

- **Priority** — Must. **Traceability** — RNF-005, RNF-006, AS-17.

#### Scenario: Core occurrence resolution is temporarily unavailable
- **WHEN** the occurrence API is unavailable during a new validation
- **THEN** Ticketing returns `503` with `CORE_OCCURRENCE_UNAVAILABLE` without recording acceptance or consuming a journey

### Requirement: Deliver each accepted validation for occupancy (RF-034, RF-035, RF-036)
The system SHALL commit the ticket update, acceptance and event staging together. Core SHALL apply asynchronous accepted events once by validation ID. A full occurrence SHALL still accept otherwise eligible tickets.

- **Priority** — Must. **Traceability** — RF-034, RF-035, RF-036, RNF-005, RNF-007, RNF-008, AS-11.

#### Scenario: The outbox insert fails
- **WHEN** a validation would be accepted but its outbox row cannot be staged
- **THEN** the ticket update and accepted history roll back together

#### Scenario: Core receives the same accepted event twice
- **WHEN** the event for a single accepted validation is delivered more than once
- **THEN** Core counts it once for that occurrence

#### Scenario: A full trip accepts a ticket during a broker outage
- **WHEN** an otherwise eligible ticket is presented on a full occurrence while RabbitMQ is unavailable
- **THEN** Ticketing accepts the validation and Core counts it once after the pending event is delivered
