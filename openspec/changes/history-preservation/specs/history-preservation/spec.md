# Spec Delta: Historical Data Preservation (RF-055)

## Purpose

Ensure historical records of disruptions, ticket validations, issued tickets/purchases, and notifications/deliveries are preserved across subsequent operational updates, cancellations, or administrative changes without data loss.

## ADDED Requirements

### Requirement: Immutable disruption revision history (RF-055)

The system SHALL record an immutable, monotonically versioned revision snapshot whenever a disruption is created, updated, or resolved, and SHALL prevent deletion of disruptions or mutation/deletion of historical revisions and referenced parent network records.

- **Priority** — Must. **Traceability** — RF-055, RF-009, RF-017, AS-27.

#### Scenario: Updating and resolving a disruption preserves every prior version
- **WHEN** an authenticated staff user creates a disruption, updates its message twice, and then resolves it
- **THEN** the disruption history contains four ordered immutable revisions (`CREATED` v1, `UPDATED` v2, `UPDATED` v3, `RESOLVED` v4), each preserving the exact message, scope, period, and status at that point in time

#### Scenario: Idempotent resolution does not duplicate history
- **WHEN** an authenticated staff user resolves an already-resolved disruption a second time
- **THEN** the system returns `200 OK` without appending a duplicate history revision

#### Scenario: Cascading deletion of disruptions is prevented
- **WHEN** an operation attempts to delete a line or planned trip referenced by an existing disruption, or to delete a disruption or mutate/delete `disruption_history`
- **THEN** the database rejects the operation with an integrity constraint violation and all disruption history records remain intact

#### Scenario: Disruption revision history endpoint enforces staff RBAC
- **WHEN** an unauthenticated user, a passenger, and a staff user each request `GET /api/v1/disruptions/{id}/history`
- **THEN** the system returns `401 Unauthorized`, `403 Forbidden`, and `200 OK` with ordered revisions, respectively

---

### Requirement: Issued ticket, purchase, and validation history preservation (RF-055)

The system SHALL preserve immutable snapshots of ticket type metadata (`code`, `name`, `validity_policy`) on issued tickets alongside purchase amount snapshots, and SHALL prevent deletion of historical purchases, tickets, or validations as well as mutation of recorded validations.

- **Priority** — Must. **Traceability** — RF-055, RF-024, RF-029, AS-27.

#### Scenario: Later catalogue edits do not alter previously issued tickets
- **WHEN** a ticket type is renamed, repriced, or deactivated after a passenger has purchased a ticket
- **THEN** the passenger's ticket summary continues to display the original ticket type name, the purchase keeps its original `amount_snapshot`, and pass validation rules use the issued ticket's preserved validity policy

#### Scenario: Deleting or mutating ticketing history is rejected
- **WHEN** an operation attempts to delete a referenced ticket type, purchase, ticket, or ticket validation, or to update a recorded ticket validation
- **THEN** the database rejects the operation with an integrity constraint violation and all historical records remain intact

---

### Requirement: Notification and delivery history preservation (RF-055)

The system SHALL preserve sent notifications, delivery attempts, and dead-letter records even after a passenger marks notifications as read, cancels subscriptions, or changes notification preferences, and SHALL prevent deletion or payload tampering of historical notifications.

- **Priority** — Must. **Traceability** — RF-055, RF-040, RF-046, RF-047, AS-27.

#### Scenario: Cancelling subscription and changing preferences preserves past notifications
- **WHEN** a passenger receives a notification, marks it as read, cancels the underlying subscription, and updates preferences
- **THEN** the historical notification and its delivery record remain persisted and retrievable with original title, body, and `readAt` timestamp

#### Scenario: Deleting or tampering with notification history is rejected
- **WHEN** an operation attempts to delete a notification, delivery record, or dead-letter entry, or to update a notification's immutable payload fields (`title`, `body`, `event_type`, `channel`)
- **THEN** the database rejects the operation with an integrity constraint violation while still permitting `read_at` updates
