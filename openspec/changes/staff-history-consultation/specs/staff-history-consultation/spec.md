# Spec Delta: Staff Activity History Consultation (RF-056)

## Purpose

Enable operational staff to consult historical activity across disruptions and ticket validations through RBAC-protected backend endpoints and the staff workspace in the shared web application.

## ADDED Requirements

### Requirement: Staff disruption activity history consultation (RF-056)

The system SHALL provide a staff-only endpoint (`GET /api/v1/staff/history/disruptions`) returning immutable disruption revision entries across disruptions in reverse chronological order (`changedAt DESC, version DESC, id DESC`), supporting optional filters (`disruptionId`, `eventType`, `from`, `to`) and a bounded `limit` (`1..200`, default `50`). The system SHALL enforce `ROLE_STAFF` authorization (`401 Unauthorized` without a valid token, `403 Forbidden` for non-staff users), reject invalid parameters with `400 VALIDATION_ERROR`, and advertise the `activity-history` module in `GET /api/v1/staff/overview`.

- **Priority** — Should. **Traceability** — RF-056, RF-017, RF-055, RNF-009, AS-02, AS-27.

#### Scenario: Staff queries disruption activity history across disruptions
- **WHEN** an authenticated staff user requests `GET /api/v1/staff/history/disruptions` with optional `disruptionId`, `eventType`, `from`, `to`, or `limit` parameters
- **THEN** the system returns `200 OK` with `Cache-Control: no-store` and a reverse-chronologically ordered JSON array of immutable `DisruptionHistoryEntryDto` revisions matching the filters

#### Scenario: Non-staff access to disruption activity history is rejected
- **WHEN** an unauthenticated visitor or an authenticated passenger requests `GET /api/v1/staff/history/disruptions`
- **THEN** the system returns `401 UNAUTHORIZED` for the unauthenticated visitor and `403 FORBIDDEN` for the passenger

#### Scenario: Invalid disruption history query parameters return validation error
- **WHEN** an authenticated staff user supplies `limit` outside `1..200`, `from` after `to`, an invalid `eventType`, or a malformed `disruptionId`
- **THEN** the system returns `400 Bad Request` with error code `VALIDATION_ERROR`

---

### Requirement: Staff ticket validation history consultation (RF-056)

The system SHALL provide a staff-only endpoint (`GET /api/v1/ticketing/validations`) returning immutable ticket validation records in reverse chronological order (`validatedAt DESC, id DESC`), enriched with each issued ticket's preserved type snapshot (`ticketTypeCode`, `ticketTypeName`), supporting optional filters (`ticketId`, `plannedTripId`, `serviceDate`, `from`, `to`) and a bounded `limit` (`1..200`, default `50`). The system SHALL enforce `ROLE_STAFF` authorization (`401 Unauthorized` without a valid token, `403 Forbidden` for passengers) and reject invalid query parameters with `400 VALIDATION_ERROR`.

- **Priority** — Should. **Traceability** — RF-056, RF-017, RF-055, RNF-009, RNF-010, AS-27.

#### Scenario: Staff queries ticket validation history with preserved ticket type snapshots
- **WHEN** an authenticated staff user requests `GET /api/v1/ticketing/validations` after ticket validations have been recorded and after a ticket type's catalogue display name is later updated
- **THEN** the system returns `200 OK` with `Cache-Control: no-store` and ordered validation records showing each ticket's preserved snapshot `ticketTypeName` and `ticketTypeCode`, honoring optional `ticketId`, `plannedTripId`, `serviceDate`, `from`, `to`, and `limit` filters

#### Scenario: Non-staff access to validation history is rejected
- **WHEN** an unauthenticated visitor or an authenticated passenger requests `GET /api/v1/ticketing/validations`
- **THEN** the system returns `401 UNAUTHORIZED` for the unauthenticated visitor and `403 FORBIDDEN` for the passenger

#### Scenario: Invalid validation history query parameters return validation error
- **WHEN** an authenticated staff user supplies `limit` outside `1..200`, `from` after `to`, an invalid ISO `serviceDate`, or a malformed `ticketId`
- **THEN** the system returns `400 Bad Request` with error code `VALIDATION_ERROR`

---

### Requirement: Staff web workspace activity history UI (RF-056)

The system SHALL expose an Activity History card on `StaffDashboard` linking to the staff-protected `/staff/history` route (`RequireStaff`) where staff can switch between **Disruptions History** and **Ticket Validations** views, filter entries, and navigate to individual disruption details. The disruption detail page (`/staff/disruptions/:id`) SHALL also display the disruption's chronological immutable revision history fetched from `GET /api/v1/disruptions/{id}/history`.

- **Priority** — Should. **Traceability** — RF-056, RF-017, RF-055, AS-02, AS-27.

#### Scenario: Staff navigates from workspace to Activity History and inspects both tabs
- **WHEN** an authenticated staff user opens `/staff`, clicks the Activity History section card to open `/staff/history`, filters disruption history by event type, and switches to the Ticket Validations tab with a service date filter
- **THEN** the UI displays the matching disruption revisions (with links to `/staff/disruptions/:id`) and recorded ticket validations with their preserved ticket type names

#### Scenario: Non-staff user cannot access /staff/history
- **WHEN** an unauthenticated visitor or an authenticated passenger navigates directly to `/staff/history`
- **THEN** `RequireStaff` blocks access and displays the generic 404 Not Found page without fetching staff history endpoints
