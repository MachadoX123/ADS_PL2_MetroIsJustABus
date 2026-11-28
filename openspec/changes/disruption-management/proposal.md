# Proposal: Disruption Management

## Why

Operational staff need a mechanism to register, update, and resolve disruptions affecting the transit network, and passengers need to see the current operational state of lines, stops, schedules, and trips. The project statement explicitly requires that *"scheduled trips may be delayed, cancelled, diverted, or otherwise disrupted"* and that *"information about disruptions should be reflected in the information provided to passengers"* (Technical Description, p. 7). It further states that *"operational staff require mechanisms for ... registering and managing disruptions"* (Technical Description, p. 7). Without this capability, passengers see stale schedules with no awareness of service changes, and staff have no tool to communicate operational changes.

## What Changes

- **Staff disruption registration**: Staff can create disruptions of type DELAY, CANCELLATION, DIVERSION, or OTHER, with a scope targeting a complete line, individual stops, particular planned trips, or a period of operation (date/time range).
- **Staff disruption lifecycle**: Staff can update an existing disruption's details and resolve/end it, transitioning its state from ACTIVE to RESOLVED.
- **Passenger-facing state reflection**: Active disruptions are reflected in line, stop, schedule, and trip information shown to passengers, including a computed operational state (NORMAL, DELAYED, CANCELLED, DIVERTED) for each affected daily occurrence.
- **Staff management entry point**: A protected staff section in the web app provides the disruption management UI, consistent with the single-app RBAC model (AS-02).
- **REST API**: New endpoints under `/api/v1/disruptions` for CRUD operations (staff-only) and passenger-readable disruption queries.

## Capabilities

### New Capabilities
- `disruption-management`: Core capability for registering, updating, resolving, and querying disruptions, and reflecting active disruptions in passenger-facing line, stop, schedule, and trip information. Covers requirements RF-007, RF-008, RF-009, RF-011, RF-013, and RF-051 from REQ/REQUISITOS.md.

### Modified Capabilities
- `network-consultation`: Passenger-facing line, stop, schedule, and trip responses now include disruption-derived state information (RF-011, RF-013). The existing `network-consultation` spec at `openspec/specs/network-consultation/spec.md` will receive a delta covering the addition of operational state fields to consultation responses.

## Impact

- **Core Service** (`DEV/services/core`): New `Disruption` domain entity, `DisruptionRepository`, `DisruptionService`, `DisruptionController`, DTOs, and Flyway migration. Extended line/stop/schedule/trip query responses to include computed disruption state.
- **Web App** (`DEV/frontend`): New staff disruption management pages (list, create, edit, resolve) and disruption state badges on passenger-facing line/stop/schedule/trip views. New API client functions and TanStack Query hooks.
- **Database** (`core_db`): New `disruptions` table and indexes via Flyway migration.
- **API Gateway**: New route configuration for `/api/v1/disruptions/**` with staff-only write access enforced server-side.
- **Security**: Staff-only write endpoints protected by JWT + role check (`RF-017`, `AS-02`); passenger read endpoints remain public per `AS-19`.

## Traceability Matrix

| Requirement | Description | Source | Priority |
|---|---|---|---|
| RF-007 | Staff registers disruptions (delay, cancellation, diversion, other) | *Technical Description p. 7* — "scheduled trips may be delayed, cancelled, diverted, or otherwise disrupted" | Must |
| RF-008 | Disruption scope: line, stops, trips, periods | *Technical Description p. 7* — "Disruptions may affect a complete line, individual stops, particular trips, or periods of operation" | Must |
| RF-009 | Staff updates and resolves disruptions | *Technical Description p. 7* — "registering and managing disruptions" | Must |
| RF-011 | Active disruptions reflected in passenger info | *Technical Description p. 7* — "Information about disruptions should be reflected in the information provided to passengers" | Must |
| RF-013 | Passenger queries show current state of affected occurrences | *Technical Description p. 7* — "Information presented to passengers should consider known changes to normal operation" | Must |
| RF-051 | Staff management entry point for disruptions | *Technical Description p. 7* — "registering and managing disruptions" (section 1.9) | Must |

## Out of Scope

- Automatic disruption detection (GPS, real-time position) — per AS-04, disruptions are manually registered.
- Push/SMS notifications for disruptions — notification delivery is a separate capability (RF-038…RF-047).
- Disruption analytics or historical reporting beyond basic history preservation (RF-054, RF-055).
- Real-time vehicle location tracking.
