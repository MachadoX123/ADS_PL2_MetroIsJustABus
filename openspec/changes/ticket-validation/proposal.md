# Proposal: Ticket Validation (RF-027 to RF-032)

## Why

A boarding validator needs to decide whether an issued ticket can be used on a dated trip, return the outcome to the operator and count an acceptance in occupancy only once. This change records the validation flow merged in PR #15 as an OpenSpec capability.

## What Changes

- Document the staff-only validation API and the Python validator simulator, including the operator's handling of uncertain responses.
- Specify dated trip resolution, the boarding window, ticket eligibility, validation history and the changes to balance, activation and expiry.
- Record request idempotency, atomic acceptance and the asynchronous event used by Core to count occupancy.

## Capabilities

### New Capabilities

- `ticket-validation`: Validate issued tickets for a dated trip, record successful validations, report rejection reasons and publish accepted validations for occupancy.

### Modified Capabilities

None.

## Impact

- `DEV/services/ticketing` handles validation, ticket state and accepted events. Core resolves dated arrivals and departures and consumes the events.
- `DEV/tools/validator-simulator` exercises the HTTP contract. My Tickets exposes the resulting state, balance and validity to the ticket owner.
- This is retrospective documentation for PR #15 and the [existing validation evidence](../../../.ai/sdd/specs/ticket-validation/validation.md).

## Out of Scope

- Ticket purchase, payment recovery and staff catalogue editing.
- Physical validator hardware, rejected-attempt history and reporting for staff.
- Capacity management, occupancy presentation and passenger notifications.
- Date-specific holidays, special timetables and a cancellation policy for boarding. This capability follows the active weekly timetable.

## Traceability Matrix

Statement references use `Automated_Software_Development_Project_Complete.v1.1.pdf`. Requirement and assumption IDs come from [REQ/REQUISITOS.md](../../../REQ/REQUISITOS.md). The numeric boarding and validity defaults are implementation decisions recorded in [the Ticket Validation design](../../../.ai/sdd/specs/ticket-validation/design.md).

| Requirement or assumption | Project statement section and excerpt | Capability behavior |
|---|---|---|
| RF-005, RF-027, RF-028, AS-09 | *Technical Description* — “Tickets must be validated when they are used.” | Resolve the active timetable on the departure date and enforce the scheduled boarding window and eligibility. |
| RF-029, RF-055, AS-09 | *Technical Description* — “determine whether a ticket is valid for the attempted use and record successful validations.” | Persist accepted validation records and return structured rejection reasons. |
| RF-030, RNF-007, AS-18 | *Technical Description* — “such as issuing the same ticket, recording the same validation, or sending the same notification multiple times.” | Replay accepted requests and refuse duplicate use of the same ticket on the same occurrence. |
| RF-025, RF-026, RF-031, AS-07, AS-08 | *Technical Description* — “Ticket validity may depend on the type of ticket, its current state, previous validations, and the time at which it is used.” | Consume journeys, activate passes on first acceptance and expose effective validity. |
| RF-032, RNF-009 | *Technical Description* — “Tickets must be validated when they are used.” | Staff use a Python simulator that calls the authenticated validation API. |
| RF-034, RF-035, RF-036, RNF-008, AS-11 | *Technical Description* — “Passenger activity, including ticket validations, may affect the occupancy information associated with a trip.” | Stage an accepted event with the ticket update. Core counts each acceptance once, including on full trips. |
| RNF-005, RNF-006, AS-17 | *Communication and Integration* — “Handling of communication failures, timeouts, and temporary component unavailability” | Refuse new validations when Core cannot resolve the trip. Retain committed events until they can be delivered. |
