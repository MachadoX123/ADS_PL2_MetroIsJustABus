# Spec Delta: Historical Data Preservation (RF-055)

## Purpose

Ensure historical records of disruptions, ticket validations, issued tickets/purchases, and notifications/deliveries are preserved across subsequent operational updates, cancellations, or administrative changes without data loss.

## ADDED Requirements

### Requirement: Immutable disruption revision history (RF-055)

The system SHALL record an immutable, monotonically versioned revision snapshot whenever a disruption is created, effectively updated, or resolved, serialized with row-level pessimistic locking (`PESSIMISTIC_WRITE`) under concurrent writes. Pre-existing disruptions backfilled on migration SHALL use event type `BASELINE` with `changed_by = NULL` whenever the author of a subsequent edit or resolution is unknown. The system SHALL prevent DML deletion of disruptions and DML mutation/deletion of historical revisions and referenced parent network records. (Privileged `TRUNCATE`/DDL operations are outside row-level trigger scope and MUST be restricted via database roles in production.)

- **Priority** — Must. **Traceability** — RF-055, RF-009, RF-017, AS-27.

#### Scenario: Updating and resolving a disruption preserves every prior version
- **WHEN** an authenticated staff user creates a disruption, updates its message twice, and then resolves it
- **THEN** the disruption history contains four ordered immutable revisions (`CREATED` v1, `UPDATED` v2, `UPDATED` v3, `RESOLVED` v4), each preserving the exact message, scope, period, and status at that point in time

#### Scenario: No-op patch does not create a spurious revision or emit an event
- **WHEN** an authenticated staff user submits a `PATCH /api/v1/disruptions/{id}` with unchanged or blank fields
- **THEN** the system returns `200 OK` without appending a new `UPDATED` revision to `disruption_history` and without emitting a `DisruptionUpdated` event

#### Scenario: Concurrent updates and resolves serialize cleanly without duplicate resolution
- **WHEN** multiple concurrent staff requests update or resolve the same disruption simultaneously
- **THEN** row-level pessimistic locking serializes version assignment with contiguous unique versions and records at most one `RESOLVED` revision

#### Scenario: Pre-existing disruptions upgraded from V19 receive BASELINE revisions
- **WHEN** Flyway upgrades an existing Core database from V19 to V20 containing active and resolved disruptions
- **THEN** each pre-existing disruption receives a v1 `BASELINE` revision, with `changed_by = NULL` when the author of a prior edit or resolution is unknown

#### Scenario: Cascading deletion of disruptions is prevented
- **WHEN** an operation attempts to delete a line or planned trip referenced by an existing disruption, or to delete a disruption or mutate/delete `disruption_history`
- **THEN** the database rejects the operation with an integrity constraint violation and all disruption history records remain intact

#### Scenario: Disruption revision history endpoint enforces staff RBAC
- **WHEN** an unauthenticated user, a passenger, and a staff user each request `GET /api/v1/disruptions/{id}/history`
- **THEN** the system returns `401 Unauthorized`, `403 Forbidden`, and `200 OK` with ordered revisions, respectively

---

### Requirement: Issued ticket, purchase, and validation history preservation (RF-055)

The system SHALL preserve immutable snapshots of ticket type metadata (`code`, `name`, `validity_policy`) and immutable ownership/reference keys (`purchase_id`, `passenger_id`, `ticket_type_id`) on issued tickets alongside purchase amount snapshots, and SHALL prevent DML deletion of historical purchases, tickets, or validations as well as DML mutation of recorded validations or immutable ticket columns.

- **Priority** — Must. **Traceability** — RF-055, RF-024, RF-029, AS-27.

#### Scenario: Later catalogue edits do not alter previously issued tickets
- **WHEN** a ticket type is renamed, repriced, or deactivated after a passenger has purchased a ticket
- **THEN** the passenger's ticket summary continues to display the original ticket type name, the purchase keeps its original `amount_snapshot`, and pass validation rules use the issued ticket's preserved validity policy

#### Scenario: Deleting or mutating ticketing history is rejected
- **WHEN** an operation attempts to delete a referenced ticket type, purchase, ticket, or ticket validation, or to update a recorded ticket validation or an issued ticket's snapshot/identity columns (`purchase_id`, `passenger_id`, `ticket_type_id`, `ticket_type_*_snapshot`, `validity_policy_snapshot`)
- **THEN** the database rejects the operation with an integrity constraint violation while valid ticket lifecycle updates (`state`, `remaining_journeys`, `first_validated_at`, `expires_at`) remain permitted

---

### Requirement: Notification and delivery history preservation (RF-055)

The system SHALL preserve sent notifications, delivery attempts, and dead-letter records even after a passenger marks notifications as read, cancels subscriptions, or changes notification preferences. The system SHALL prevent DML deletion of `notifications`, `notification_deliveries`, and `dead_letter_queue`; SHALL make `dead_letter_queue` completely immutable (`UPDATE` and `DELETE` rejected); SHALL make delivery identity columns (`notification_id`, `channel`) immutable while permitting retry status/attempt updates; and SHALL make notification payload fields immutable and `read_at` write-once (cannot be modified or cleared once set).

- **Priority** — Must. **Traceability** — RF-055, RF-040, RF-046, RF-047, AS-27.

#### Scenario: Cancelling subscription and changing preferences preserves past notifications
- **WHEN** a passenger receives a notification, marks it as read, cancels the underlying subscription, and updates preferences
- **THEN** the historical notification and its delivery record remain persisted and retrievable with original title, body, and `readAt` timestamp

#### Scenario: Deleting or tampering with notification history is rejected
- **WHEN** an operation attempts to delete a notification, delivery record, or dead-letter entry, or to update a dead-letter entry, a delivery's `notification_id`/`channel`, a notification's immutable payload fields (`title`, `body`, `event_type`, `channel`), or an already-set `notifications.read_at`
- **THEN** the database rejects the operation with an integrity constraint violation while still permitting initial transition of `notifications.read_at` from `NULL` to a timestamp and delivery retry progress updates (`status`, `attempts`, `last_error`)
