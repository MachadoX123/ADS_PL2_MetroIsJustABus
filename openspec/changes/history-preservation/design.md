# Design: Historical Data Preservation (RF-055)

## Architecture Overview

Each microservice owns its isolated PostgreSQL database (`core_db`, `ticketing_db`, `notifications_db`) and enforces RF-055 at both the **application layer** and the **database layer** (foreign-key `ON DELETE RESTRICT` + PL/pgSQL `BEFORE UPDATE/DELETE` triggers raising SQLState `23001` `restrict_violation`).

```
Staff / Passenger / Validator
   │
   ├─► Core (core_db, Flyway V20)
   │     ├─ disruptions (FKs -> ON DELETE RESTRICT, BEFORE DELETE blocked, PESSIMISTIC_WRITE on update/resolve)
   │     └─ disruption_history (append-only v1..vN, CREATED/UPDATED/RESOLVED/BASELINE, BEFORE UPDATE/DELETE blocked)
   │
   ├─► Ticketing (ticketing_db, Flyway V6)
   │     ├─ purchases (amount_snapshot, BEFORE DELETE blocked)
   │     ├─ tickets (ticket_type_*_snapshot + identity FKs immutable on UPDATE, BEFORE DELETE blocked)
   │     └─ ticket_validations (ON DELETE RESTRICT, BEFORE UPDATE/DELETE blocked)
   │
   └─► Notifications (notifications_db, Flyway V6)
         ├─ notifications (BEFORE DELETE blocked, payload immutable, read_at write-once)
         ├─ notification_deliveries (FK -> ON DELETE RESTRICT, BEFORE DELETE blocked, notification_id/channel immutable)
         └─ dead_letter_queue (BEFORE UPDATE/DELETE blocked — fully immutable)
```

> **Scope of database triggers (DML vs DDL/`TRUNCATE`):** PostgreSQL row-level `BEFORE UPDATE` / `BEFORE DELETE` triggers enforce immutability against all standard DML operations (`UPDATE`/`DELETE`) by application connections. Privileged administrative operations (`TRUNCATE`, `DROP TRIGGER`, `ALTER TABLE`) bypass row-level triggers by PostgreSQL design and MUST be prevented in production by revoking `TRUNCATE` and DDL privileges from the runtime application database roles.

## Database Migrations

### 1. Core — `V20__preserve_disruption_history.sql`
- Drops existing cascading foreign keys on `disruptions.line_id` and `disruptions.planned_trip_id` and recreates them as `fk_disruptions_line` and `fk_disruptions_planned_trip` with `ON DELETE RESTRICT`.
- Creates `disruption_history` with `id` (UUID), `disruption_id` (`REFERENCES disruptions(id) ON DELETE RESTRICT`), `version` (`>= 1`, unique per `disruption_id`), `event_type` (`CREATED`, `UPDATED`, `RESOLVED`, `BASELINE`), full disruption field snapshots (`type`, `message`, `scope_type`, `line_id`, `line_name`, `stop_ids`, `planned_trip_id`, `planned_trip_label`, `start_time`, `end_time`, `status`, `resolved_at`), `changed_by`, `changed_at`, `created_at`, and `updated_at`.
- Backfills pre-existing `disruptions` rows as version `1` with dedicated `event_type = 'BASELINE'`, setting `changed_by = created_by` only for untouched active disruptions (`status = 'ACTIVE' AND updated_at = created_at`) and `changed_by = NULL` when the author of a subsequent edit or resolution is unknown.
- Attaches `prevent_disruption_history_mutation()` (`USING ERRCODE = '23001'`) on `disruption_history` (`BEFORE UPDATE OR DELETE`) and `disruptions` (`BEFORE DELETE`).
- **Concurrency & no-op updates:** `DisruptionService.updateDisruption` and `resolveDisruption` acquire a row-level `PESSIMISTIC_WRITE` lock (`DisruptionRepository.findByIdForUpdate`) before computing `MAX(version) + 1` or checking `RESOLVED` status, preventing version collisions and duplicate `RESOLVED` entries under concurrent requests. A `PATCH` that modifies no effective field skips saving, appends no `UPDATED` revision, and emits no `DisruptionUpdated` event.

### 2. Ticketing — `V6__preserve_ticket_and_validation_history.sql`
- Adds `ticket_type_code_snapshot`, `ticket_type_name_snapshot`, and `validity_policy_snapshot` to `tickets`, backfills existing rows from `ticket_types`, sets `NOT NULL`, and adds `populate_ticket_type_snapshot()` (`BEFORE INSERT`) so raw SQL inserts also preserve snapshots.
- Attaches `prevent_ticketing_history_loss()` (`USING ERRCODE = '23001'`) on `ticket_validations` (`BEFORE UPDATE OR DELETE`), `tickets` (`BEFORE DELETE`), and `purchases` (`BEFORE DELETE`).
- Attaches `prevent_ticket_immutable_columns_mutation()` (`BEFORE UPDATE` on `tickets`, `USING ERRCODE = '23001'`) blocking changes to `purchase_id`, `passenger_id`, `ticket_type_id`, `ticket_type_code_snapshot`, `ticket_type_name_snapshot`, and `validity_policy_snapshot` while still permitting valid lifecycle updates (`state`, `remaining_journeys`, `first_validated_at`, `expires_at`, `updated_at`).

### 3. Notifications — `V6__preserve_notification_history.sql`
- Replaces `ON DELETE CASCADE` on `notification_deliveries.notification_id` with `ON DELETE RESTRICT`.
- Attaches `prevent_notification_history_delete()` (`USING ERRCODE = '23001'`) on `notifications` (`BEFORE DELETE`), `notification_deliveries` (`BEFORE DELETE`), and `dead_letter_queue` (`BEFORE UPDATE OR DELETE`, making DLQ entries fully immutable).
- Attaches `prevent_notification_delivery_identity_mutation()` (`BEFORE UPDATE` on `notification_deliveries`) rejecting changes to `notification_id` or `channel`, while allowing delivery retry updates (`status`, `attempts`, `last_error`, `updated_at`).
- Attaches `prevent_notification_content_mutation()` (`BEFORE UPDATE` on `notifications`) rejecting changes to `passenger_id`, `event_id`, `event_type`, `channel`, `title`, or `body`, and enforcing write-once semantics on `read_at` (cannot be modified or cleared once non-null).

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

Staff -> DisruptionController: PATCH /api/v1/disruptions/{id} (1st effective edit)
DisruptionController -> DisruptionService: updateDisruption(id, dto, staffId)
DisruptionService -> core_db: SELECT ... FOR UPDATE + UPDATE disruptions + INSERT disruption_history (v2, UPDATED)
DisruptionService -> Outbox: publishDisruptionUpdated

Staff -> DisruptionController: PATCH /api/v1/disruptions/{id} (2nd effective edit)
DisruptionController -> DisruptionService: updateDisruption(id, dto, staffId)
DisruptionService -> core_db: SELECT ... FOR UPDATE + UPDATE disruptions + INSERT disruption_history (v3, UPDATED)
DisruptionService -> Outbox: publishDisruptionUpdated

Staff -> DisruptionController: PATCH /api/v1/disruptions/{id} (no-op: same values / empty)
DisruptionController -> DisruptionService: updateDisruption(id, dto, staffId)
DisruptionService -> core_db: SELECT ... FOR UPDATE (no write, no history revision, no event)

Staff -> DisruptionController: POST /api/v1/disruptions/{id}/resolve
DisruptionController -> DisruptionService: resolveDisruption(id, staffId)
DisruptionService -> core_db: SELECT ... FOR UPDATE + UPDATE disruptions (RESOLVED) + INSERT disruption_history (v4, RESOLVED)
DisruptionService -> Outbox: publishDisruptionResolved
```
