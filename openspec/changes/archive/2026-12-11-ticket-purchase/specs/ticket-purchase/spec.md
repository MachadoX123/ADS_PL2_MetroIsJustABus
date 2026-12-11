# Spec Delta: Ticket Purchase & Issuance

## Purpose

Define how passengers browse available ticket types, complete simulated purchases, and consult their own issued tickets even when purchases are retried or Notifications is unavailable.

## ADDED Requirements

### Requirement: Ticket catalogue (RF-018)
The system SHALL support single-journey, ten-journey, 24-hour and monthly ticket types. The read-only catalogue SHALL return available entries with their configured price, currency and applicable conditions.

- **Priority** — Must. **Traceability** — RF-018, AS-06.

#### Scenario: Browse the four configured types
- **WHEN** a visitor opens the catalogue and all four types are available
- **THEN** the system returns the four types, their configured fares and their journey limits or validity policies

#### Scenario: A configured type becomes unavailable
- **WHEN** a visitor requests the catalogue after a type has been made unavailable
- **THEN** the system omits that type from the results

### Requirement: Authenticated passenger purchase (RF-020)
The system SHALL restrict checkout to authenticated passengers. The system SHALL obtain the passenger identity from the verified session and the fare from the selected available ticket type.

- **Priority** — Must. **Traceability** — RF-020, RNF-009.

#### Scenario: Anonymous or staff checkout request
- **WHEN** a purchase is requested without a valid passenger session
- **THEN** the system returns `401` for missing or invalid authentication, or `403` for authenticated staff, before attempting payment or creating a purchase

#### Scenario: Selected type is unavailable
- **WHEN** an authenticated passenger submits a purchase for an unavailable ticket type
- **THEN** the system returns `404` without attempting payment

### Requirement: Simulated payment (RF-021)
The system SHALL use simulated payment and support server-configured approval, rejection and timeout. The system SHALL issue a ticket only after payment approval is confirmed.

- **Priority** — Must. **Traceability** — RF-021, RF-023, RNF-006, AS-05.

#### Scenario: Payment is approved
- **WHEN** the simulator confirms payment for a new purchase
- **THEN** the system completes the purchase and issues one ticket for the selected type and authenticated passenger

#### Scenario: Payment is rejected
- **WHEN** the simulator definitively rejects a purchase
- **THEN** the system returns `422` and issues no ticket

#### Scenario: Payment outcome is unknown
- **WHEN** the simulator returns a timeout with an unknown payment result
- **THEN** the system returns `202` without a ticket and a same-key retry does not initiate a second payment

### Requirement: Purchase idempotency (RF-022)
The system SHALL require an `Idempotency-Key` for purchase requests and scope the key to the authenticated passenger. The system SHALL return the existing outcome for the same operation and reject reuse of the key for a different ticket type.

- **Priority** — Must. **Traceability** — RF-022, RNF-007, AS-18.

#### Scenario: Completed purchase is retried
- **WHEN** a passenger retries a completed purchase with the same key and selected type
- **THEN** the response identifies the original purchase and ticket and no new payment or issuance occurs

#### Scenario: Purchase key is reused with another type
- **WHEN** a passenger submits a different ticket type under a key already used by that passenger
- **THEN** the system returns `409` and does not attempt another payment

#### Scenario: Purchase key is missing
- **WHEN** an authenticated passenger submits a purchase without an idempotency key
- **THEN** the system returns `400` and does not attempt payment

### Requirement: Purchase compensation and recovery (RF-023)
The system SHALL attempt to reverse a confirmed approval if issuance fails. The system SHALL report compensation only after reversal is confirmed and retain a recoverable outcome when payment or reversal remains uncertain. Reconciliation SHALL use the original payment operation's result without a second authorization.

- **Priority** — Must. **Traceability** — RF-023, RNF-008, AS-18.

#### Scenario: Issuance fails after approval
- **WHEN** issuance fails after confirmed payment approval and the simulator confirms reversal
- **THEN** the purchase is marked compensated and no ticket exists for it

#### Scenario: Reversal remains uncertain
- **WHEN** the system cannot confirm reversal after an issuance failure
- **THEN** the purchase remains pending compensation and no successful sale is reported

#### Scenario: Reconciliation confirms late approval
- **WHEN** recovery confirms approval of the original timed-out payment and issuance succeeds
- **THEN** the system completes the original purchase and issues exactly one ticket without a second payment authorization

### Requirement: Initial ticket state and pass activation (RF-025, RF-026)
The system SHALL issue new tickets in `COMPRADO` with the full configured balance for journey-limited types. For a time-based pass the system SHALL defer the validity start until the first accepted validation.

- **Priority** — Must. **Traceability** — RF-025, RF-026, AS-07, AS-08.

#### Scenario: A ten-journey ticket is issued
- **WHEN** a passenger completes a purchase of a ten-journey ticket
- **THEN** the ticket is `COMPRADO` with all ten journeys available

#### Scenario: A daily pass is issued
- **WHEN** a passenger completes a purchase of a 24-hour pass
- **THEN** the pass is `COMPRADO` with no journey balance, first-validation date or expiry date

### Requirement: My Tickets (RF-024, RF-025, RF-026)
The system SHALL allow an authenticated passenger to consult only tickets associated with their own account, with the type, effective state, remaining journeys where applicable and validity data where available.

- **Priority** — Must for ownership and list contents. **Traceability** — RF-024, RF-025, RF-026, RNF-010 (Should).

#### Scenario: Two passengers consult their tickets
- **WHEN** two authenticated passengers with different issued tickets request their lists
- **THEN** each passenger sees only their own tickets with their applicable balance and validity information

#### Scenario: An existing ticket has reached its deadline
- **WHEN** a passenger lists a purchased or active ticket at or after its effective expiry
- **THEN** My Tickets reports `EXPIRADO` without persisting a state change during the read

### Requirement: Purchase isolation from Notifications (RNF-004)
The system SHALL keep checkout and My Tickets available during a Notifications outage when the services required by Ticketing are healthy.

- **Priority** — Must. **Traceability** — RNF-004, AS-17.

#### Scenario: Notifications is unavailable
- **WHEN** Notifications cannot be reached and a passenger completes an approved purchase
- **THEN** the ticket is issued and retrievable through My Tickets
