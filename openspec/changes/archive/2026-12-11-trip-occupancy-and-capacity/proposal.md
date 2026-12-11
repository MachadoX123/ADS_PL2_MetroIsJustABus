# Proposal

## Why

Staff need to set the capacity of scheduled trips and monitor how many distinct ticket validations each dated occurrence has recorded. Passengers need to see whether seats are available when they consult schedules. This proposal documents the behavior delivered in PR #13 and integrated with ticket validation in PR #15.

## What Changes

- Record how staff configure capacity on a planned trip and reach the editor from the staff dashboard.
- Specify how Core tracks accepted validations by occurrence and service date, with eventual updates and duplicate suppression.
- Specify when the trip shows as full and how that status relates to ticket validation.
- Document which capacity and occupancy fields appear in the public and staff views.

## Capabilities

### New Capabilities

- `trip-occupancy-and-capacity` — Capacity configuration, occupancy by dated occurrence and role-specific availability in the schedules view.

### Modified Capabilities

## Scope

The planned trip is the unit of capacity management. Ticket eligibility and event publication belong to Ticket Validation. Occupancy alert preferences and delivery belong to Notifications and Subscriptions.

## Traceability

The source is §7, Technical Description, of the project statement v1.1. The team decisions and priorities are recorded in the requirements catalogue.

| Requirement | Priority and assumption | Project statement trace |
|---|---|---|
| RF-033 | Must, AS-10 | “monitoring the occupancy of scheduled trips and their available capacity” |
| RF-034, RF-035, RF-036 | Must, AS-11 | “Passenger activity, including ticket validations, may affect the occupancy information associated with a trip.” |
| RF-037 | Must, AS-24 | “Capacity information should be available to operational staff and, where appropriate, to passengers.” |
| RF-014 | Should, AS-11 | Public schedule consultation includes capacity and availability when there is data for the requested service date. |

## Impact

The documented flow spans Core, the Ticketing outbox, RabbitMQ and the frontend. The existing behavior and verification evidence are described in the [requirements catalogue](../../../REQ/REQUISITOS.md#17-ocupação-e-capacidade) and [feature validation log](../../../.ai/sdd/specs/trip-occupancy-and-capacity/validation.md).

Refs [issue #12](https://github.com/MachadoX123/ADS_PL2_MetroIsJustABus/issues/12), [PR #13](https://github.com/MachadoX123/ADS_PL2_MetroIsJustABus/pull/13) and [PR #15](https://github.com/MachadoX123/ADS_PL2_MetroIsJustABus/pull/15).
