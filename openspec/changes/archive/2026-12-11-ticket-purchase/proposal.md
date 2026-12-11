# Proposal: Ticket Purchase and Issuance

## Why

Passengers need to buy tickets and see which tickets are associated with their account. OpenSpec currently has no capability describing the purchase flow delivered in PR #9, including what happens when payment fails or a request is retried.

## What Changes

- Register the merged purchase flow for RF-018 and RF-020–RF-024, plus the issuance and read-side parts of RF-025 and RF-026.
- Specify the four catalogue types, authenticated checkout, simulated payment, idempotent issuance, compensation and the passenger's own ticket list.
- Record the boundaries of the existing implementation and link its evidence in [the Ticket Purchase validation log](../../../.ai/sdd/specs/ticket-purchase/validation.md).

## Capabilities

### New Capabilities

- `ticket-purchase`: Read-only catalogue, passenger checkout, simulated payment and recovery, ticket issuance and My Tickets.

### Modified Capabilities

None.

## Impact

- `DEV/services/ticketing` owns the catalogue read, purchases, simulated payments and issued tickets. Core verifies passenger identity.
- `DEV/frontend` provides the catalogue, checkout and My Tickets pages. Nginx routes their API requests to Ticketing.
- The documentation records the contracts already in `main` at `ff60663`.

## Out of Scope

- Staff catalogue editing and price management (RF-019 and RF-050).
- Boarding validation, consumption of journeys, pass activation and occupancy updates.
- Real payment providers, customer refunds and ticket transfers. Reversing a failed simulated sale is internal compensation.
- Durable recovery of uncertain simulator operations across process restarts. The current limitation is recorded in [the technical design](design.md).

## Traceability Matrix

The statement references below use `Automated_Software_Development_Project_Complete.v1.1.pdf`, the version checked into this repository. Requirement and assumption IDs are defined in [REQ/REQUISITOS.md](../../../REQ/REQUISITOS.md).

| Requirement or assumption | Project statement section and excerpt | Capability behavior |
|---|---|---|
| RF-018, AS-06 | *Technical Description* — “Ticket types may differ in their price, period of validity, conditions of use, or number of permitted journeys.” | Four ticket types with configured fares and conditions. |
| RF-020, RF-024, RNF-009, RNF-010 | *Technical Description* — “Passengers should be able to acquire tickets and consult the tickets associated with their account.” | Authenticated passenger checkout and ownership-scoped ticket listing. |
| RF-021, AS-05, RNF-006 | *Technical Description* — “handle communication failures without causing unintended effects” | Server-configured simulated approval, rejection and timeout. AS-05 defines the simulator. |
| RF-022, RNF-007, AS-18 | *Technical Description* — “such as issuing the same ticket” | A retry of the same purchase cannot issue a second ticket. |
| RF-023, RNF-008, AS-18 | *Communication and Integration* — “Appropriate mechanisms for maintaining consistency when an operation involves multiple components.” | Confirmed approval precedes issuance. Failed issuance can trigger compensation of that payment. |
| RF-025, RF-026, AS-07, AS-08 | *Technical Description* — “Ticket validity may depend on the type of ticket, its current state, previous validations, and the time at which it is used.” | New tickets start in `COMPRADO`. My Tickets returns state, balance and validity, while pass activation is owned by boarding validation. |
| RNF-004, AS-17 | *Technical Description* — “a failure of the notification functionality should not prevent passengers from consulting lines, stops, and schedules or using other unrelated functionality.” | Notifications is independent of checkout and ticket listing. |
