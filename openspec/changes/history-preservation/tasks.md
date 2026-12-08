# Tasks: Historical Data Preservation (RF-055)

- [x] **TASK-HIS-01** — Core schema migration `V18__preserve_disruption_history.sql`
  - **Type:** Database / Flyway | **Repository:** `DEV/services/core` | **Area:** Disruptions | **Traceability:** RF-055, RNF-015 | **Dependencies:** Core `V17`
  - **Completion:** Replaces `ON DELETE CASCADE` on `disruptions` with `ON DELETE RESTRICT`, creates append-only `disruption_history` with backfill from V17, and adds PostgreSQL immutability triggers.
- [x] **TASK-HIS-02** — Core disruption revision tracking & staff history endpoint
  - **Type:** Backend | **Repository:** `DEV/services/core` | **Area:** Disruptions / Security | **Traceability:** RF-055, RF-009, RF-017 | **Dependencies:** TASK-HIS-01
  - **Completion:** `DisruptionService` records `CREATED`/`UPDATED`/`RESOLVED` snapshots without duplicating on idempotent resolve; `GET /api/v1/disruptions/{id}/history` restricted to `STAFF`.
- [x] **TASK-HIS-03** — Ticketing schema migration `V6__preserve_ticket_and_validation_history.sql` and snapshot reads
  - **Type:** Database + Backend | **Repository:** `DEV/services/ticketing` | **Area:** Tickets & Validations | **Traceability:** RF-055, RF-024, RF-029 | **Dependencies:** Ticketing `V5`
  - **Completion:** Adds and backfills ticket type snapshots on `tickets`, reads snapshots in `TicketSummaryResponse` and `TicketValidationRules`, and blocks deletion/mutation of historical rows via PostgreSQL triggers.
- [x] **TASK-HIS-04** — Notifications schema migration `V6__preserve_notification_history.sql`
  - **Type:** Database + Backend | **Repository:** `DEV/services/notifications` | **Area:** Notifications & Deliveries | **Traceability:** RF-055, RF-046, RF-047 | **Dependencies:** Notifications `V5`
  - **Completion:** Replaces `ON DELETE CASCADE` on `notification_deliveries` with `ON DELETE RESTRICT` and blocks deletion or content tampering on `notifications`, `notification_deliveries`, and `dead_letter_queue`.
- [x] **TASK-HIS-05** — Automated unit, integration (Testcontainers PostgreSQL), and static analysis verification
  - **Type:** Verification | **Repository:** `core`, `ticketing`, `notifications` | **Area:** Tests & Quality Gate | **Traceability:** RF-055, RP-005, RP-006, RP-009 | **Dependencies:** TASK-HIS-01..04
  - **Completion:** Verified locally: `core` 226/226 tests + 0 Checkstyle violations + PMD OK; `ticketing` 229/229 tests + 0 Checkstyle violations; `notifications` 44/44 tests (including Testcontainers PostgreSQL 16 + Flyway V18/V6/V6, concurrency, no-op PATCH, and immutability triggers).
