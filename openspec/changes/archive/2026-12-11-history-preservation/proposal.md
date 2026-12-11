# Proposal: Historical Data Preservation (RF-055)

## Why

MetroIsJustABus records operational and transactional events across three independent services (`core`, `ticketing`, and `notifications`). An audit of `main` against **RF-055** revealed three gaps where later edits or deletions could erase past operational history:

1. **Core (`disruptions`):** `PATCH /api/v1/disruptions/{id}` overwrote fields in place without preserving earlier revisions, and `V13__create_disruptions_table.sql` defined `ON DELETE CASCADE` on `line_id` and `planned_trip_id`.
2. **Ticketing (`tickets` & `ticket_validations`):** Issued tickets relied dynamically on `ticket_types.name` / `validity_policy` (so later catalogue updates altered how past tickets appeared or behaved), and `ticket_validations` lacked database-level protection against `UPDATE` or `DELETE`.
3. **Notifications (`notifications`, `notification_deliveries`, `dead_letter_queue`):** `V4__create_notification_deliveries_table.sql` defined `ON DELETE CASCADE` on `notification_id`, and notification tables lacked database-level protection against deleting historical rows or mutating sent payloads.

## What Changes

- **Core (`V20__preserve_disruption_history.sql`):**
  - Replaces `ON DELETE CASCADE` on `disruptions.line_id` and `disruptions.planned_trip_id` with `ON DELETE RESTRICT`.
  - Adds an append-only `disruption_history` table storing immutable revision snapshots (`CREATED`, `UPDATED`, `RESOLVED`) with backfill for existing rows and database triggers preventing updates/deletes on history or deletion of disruptions.
  - Updates `DisruptionService` to append a revision on every create, update, and first resolve, and exposes staff-only `GET /api/v1/disruptions/{id}/history`.
- **Ticketing (`V6__preserve_ticket_and_validation_history.sql`):**
  - Adds immutable ticket type snapshot columns (`ticket_type_code_snapshot`, `ticket_type_name_snapshot`, `validity_policy_snapshot`) to `tickets` with backfill and a `BEFORE INSERT` fallback trigger.
  - Updates `Ticket`, `TicketSummaryResponse`, and `TicketValidationRules` to read preserved snapshots.
  - Adds PostgreSQL triggers blocking `UPDATE`/`DELETE` on `ticket_validations` and `DELETE` on `tickets` and `purchases`.
- **Notifications (`V6__preserve_notification_history.sql`):**
  - Replaces `ON DELETE CASCADE` on `notification_deliveries.notification_id` with `ON DELETE RESTRICT`.
  - Adds PostgreSQL triggers blocking `DELETE` on `notifications`, `notification_deliveries`, and `dead_letter_queue`, and preventing mutation of historical notification payload fields (while allowing `read_at` updates).

## Capabilities

### New Capabilities

- `history-preservation`: End-to-end preservation of disruption revisions, issued tickets/purchases, ticket validations, and notification/delivery records against subsequent updates or deletions.

### Modified Capabilities

- `disruption-management`: Appends immutable revisions on create, update, and resolve, and adds staff-only `GET /api/v1/disruptions/{id}/history`.

## Impact

- `DEV/services/core`: Flyway `V20`, `DisruptionHistory*` domain/repository/DTO, `DisruptionService`, `DisruptionController`, `SecurityConfig`, unit and PostgreSQL Testcontainers integration tests.
- `DEV/services/ticketing`: Flyway `V6`, `Ticket`, `TicketSummaryResponse`, `TicketValidationRules`, PostgreSQL Testcontainers integration tests.
- `DEV/services/notifications`: Flyway `V6`, `Notification`, PostgreSQL Testcontainers integration tests.

## Out of Scope

- Staff dashboard UI and aggregated historical query endpoints across disruptions and validations (**RF-056**).
- Filtered staff ticket usage and validation analytics (**RF-052**).
- Modifying previously applied Flyway migrations (`V1`–`V19` in Core, `V1`–`V5` in Ticketing and Notifications).

## Traceability Matrix

| Requirement / Assumption | Project Statement Section and Excerpt | Behavior Delivered |
|---|---|---|
| RF-055, AS-27 | *Technical Description* — "Historical information may be relevant for understanding previous system activity and operation." | Immutable revision trail for disruptions, ticket/purchase snapshots, immutable validations, and delete/mutation-protected notification & delivery history. |
| RF-017, RNF-009 | *Technical Description* — "Operational staff require mechanisms for maintaining network and schedule information" | `GET /api/v1/disruptions/{id}/history` restricted to `ROLE_STAFF` (`401` unauthenticated, `403` passenger). |
| RNF-015 | *Deployment and Infrastructure* — "persistent data" | Upgrade-safe Flyway migrations backfilling existing rows without data loss. |
