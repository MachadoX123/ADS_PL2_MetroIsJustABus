# Design: Historical Data Preservation (RF-055)

## Architecture Overview

Each microservice owns its isolated PostgreSQL database (`core_db`, `ticketing_db`, `notifications_db`) and enforces RF-055 at both the **application layer** and the **database layer** (foreign-key `ON DELETE RESTRICT` + PL/pgSQL `BEFORE UPDATE/DELETE` triggers raising SQLState `23001` `restrict_violation`).

```
Staff / Passenger / Validator
   │
   ├─► Core (core_db, Flyway V18)
   │     ├─ disruptions (FKs -> ON DELETE RESTRICT, BEFORE DELETE blocked)
   │     └─ disruption_history (append-only v1..vN, BEFORE UPDATE/DELETE blocked)
   │
   ├─► Ticketing (ticketing_db, Flyway V6)
   │     ├─ purchases (amount_snapshot, BEFORE DELETE blocked)
   │     ├─ tickets (ticket_type_*_snapshot, BEFORE DELETE blocked)
   │     └─ ticket_validations (ON DELETE RESTRICT, BEFORE UPDATE/DELETE blocked)
   │
   └─► Notifications (notifications_db, Flyway V6)
         ├─ notifications (BEFORE DELETE blocked, payload fields immutable; read_at mutable)
         ├─ notification_deliveries (FK -> ON DELETE RESTRICT, BEFORE DELETE blocked)
         └─ dead_letter_queue (BEFORE DELETE blocked)
```

## Database Migrations

### 1. Core — `V18__preserve_disruption_history.sql`
- Drops existing cascading foreign keys on `disruptions.line_id` and `disruptions.planned_trip_id` and recreates them as `fk_disruptions_line` and `fk_disruptions_planned_trip` with `ON DELETE RESTRICT`.
- Creates `disruption_history` with `id` (UUID), `disruption_id` (`REFERENCES disruptions(id) ON DELETE RESTRICT`), `version` (`>= 1`, unique per `disruption_id`), `event_type` (`CREATED`, `UPDATED`, `RESOLVED`), full disruption field snapshots (`type`, `message`, `scope_type`, `line_id`, `line_name`, `stop_ids`, `planned_trip_id`, `planned_trip_label`, `start_time`, `end_time`, `status`, `resolved_at`), `changed_by`, `changed_at`, `created_at`, and `updated_at`.
- Backfills pre-existing `disruptions` rows as version `1`.
- Attaches `prevent_disruption_history_mutation()` (`USING ERRCODE = '23001'`) on `disruption_history` (`BEFORE UPDATE OR DELETE`) and `disruptions` (`BEFORE DELETE`).

### 2. Ticketing — `V6__preserve_ticket_and_validation_history.sql`
- Adds `ticket_type_code_snapshot`, `ticket_type_name_snapshot`, and `validity_policy_snapshot` to `tickets`, backfills existing rows from `ticket_types`, sets `NOT NULL`, and adds `populate_ticket_type_snapshot()` (`BEFORE INSERT`) so raw SQL inserts also preserve snapshots.
- Attaches `prevent_ticketing_history_loss()` (`USING ERRCODE = '23001'`) on `ticket_validations` (`BEFORE UPDATE OR DELETE`), `tickets` (`BEFORE DELETE`), and `purchases` (`BEFORE DELETE`).

### 3. Notifications — `V6__preserve_notification_history.sql`
- Replaces `ON DELETE CASCADE` on `notification_deliveries.notification_id` with `ON DELETE RESTRICT`.
- Attaches `prevent_notification_history_delete()` (`BEFORE DELETE`) on `notifications`, `notification_deliveries`, and `dead_letter_queue`.
- Attaches `prevent_notification_content_mutation()` (`BEFORE UPDATE` on `notifications`) rejecting changes to `passenger_id`, `event_id`, `event_type`, `channel`, `title`, or `body`, while allowing `read_at` and `updated_at` transitions.

## API Contract

### `GET /api/v1/disruptions/{id}/history` (Core)
- **Authorization:** `ROLE_STAFF` only (`401 UNAUTHORIZED` if unauthenticated, `403 FORBIDDEN` if passenger).
- **Responses:**
  - `200 OK`: JSON array of `DisruptionHistoryEntryDto` ordered by `version ASC`.
  - `404 NOT FOUND`: `{ "error": { "code": "DISRUPTION_NOT_FOUND", "message": "..." } }`.

## Sequence: Disruption Lifecycle with Immutable History

```
Staff -> DisruptionController: POST /api/v1/disruptions
DisruptionController -> DisruptionService: createDisruption(dto, staffId)
DisruptionService -> core_db: INSERT disruptions + INSERT disruption_history (v1, CREATED)
DisruptionService -> Outbox: publishDisruptionCreated

Staff -> DisruptionController: PATCH /api/v1/disruptions/{id}
DisruptionController -> DisruptionService: updateDisruption(id, dto, staffId)
DisruptionService -> core_db: UPDATE disruptions + INSERT disruption_history (v2, UPDATED)
DisruptionService -> Outbox: publishDisruptionUpdated

Staff -> DisruptionController: POST /api/v1/disruptions/{id}/resolve
DisruptionController -> DisruptionService: resolveDisruption(id, staffId)
DisruptionService -> core_db: UPDATE disruptions (RESOLVED) + INSERT disruption_history (v3, RESOLVED)
DisruptionService -> Outbox: publishDisruptionResolved
```
