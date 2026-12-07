# Technical Design: Ticket Validation

**Branch** `14-feat-ticket-validation`  
**Issue** #14  
**Phase** PL6 — Technical design  
**Status** Proposed for review

## 1. Component responsibilities

| Component | Responsibility |
|---|---|
| Validator simulator | A standard-library Python CLI in `DEV/tools/validator-simulator/` that uses a staff session for the first slice. It sends the ticket UUID, planned trip UUID and service date to the Ticketing API and prints the outcome. It keeps the same idempotency key when retrying an attempt after a transport error. |
| Ticketing | Authorises the request, resolves the dated occurrence with Core, evaluates the ticket, and records accepted validations and their events. The existing My Tickets API reads the updated ticket. |
| Core | Owns dated trip occurrences. A proposed endpoint delegates to the resolver from draft PR #13. The existing draft consumer updates occupancy from accepted-validation events. |
| Outbox and RabbitMQ | Reuse the publisher and consumer from draft PR #13. The publisher delivers only committed outbox entries. Core deduplicates on the validation UUID. |

## 2. Proposed REST contracts

### Validator simulator → Ticketing

`POST /api/v1/ticketing/validations`

Use the existing bearer JWT flow, with a non-blank `Idempotency-Key` of up to 255 characters and the existing `X-Correlation-ID` convention. The simulator supplies the planned departure's service date, even if the validation happens after midnight. Ticketing takes the validation instant from its server clock.

Request:

```json
{
  "ticketId": "b1a8f54c-3a45-44f0-a080-2a09d2419c56",
  "plannedTripId": "41ac6879-29e7-4aea-ab57-6b5bd78b2af4",
  "serviceDate": "2026-11-28"
}
```

Suggested success response. A new acceptance returns `201`. A successful replay returns `200` with the original result.

```json
{
  "validationId": "14cf196f-cfa4-4d38-969c-15f66325ddd6",
  "ticketId": "b1a8f54c-3a45-44f0-a080-2a09d2419c56",
  "occurrenceId": "59c410ee-af25-4c89-aad8-aa4e65c62632",
  "validatedAt": "2026-11-28T13:00:00Z",
  "outcome": "ACCEPTED"
}
```

Use Jakarta-validated request records and explicit response records. Errors use the shared `{ "error": { "code": "...", "message": "..." } }` format. The simulator displays the message.

| HTTP | Proposed result |
|---|---|
| 400 | Missing or malformed fields, date or idempotency key. |
| 401 / 403 | The existing authentication and authorisation flow denies the request. |
| 404 | Ticket or planned trip not found, or `TRIP_NOT_SCHEDULED` for the supplied service date. |
| 409 | `IDEMPOTENCY_KEY_REUSED` for a key previously accepted with a different request. `TICKET_ALREADY_USED_ON_OCCURRENCE` for another attempt against the same ticket and occurrence. |
| 422 | Business rejection such as `TICKET_EXPIRED`, `TICKET_CANCELLED`, `TICKET_EXHAUSTED`, `TRIP_VALIDATION_TOO_EARLY` or `TRIP_VALIDATION_TOO_LATE`. |
| 503 | Core could not resolve the occurrence because it was unavailable. The attempt can be retried. |

### Ticketing → Core

Internal route `PUT /api/v1/trip-occurrences/{plannedTripId}/{serviceDate}`. Both path fields are required. Use a UUID and an ISO date (`YYYY-MM-DD`). Core checks the schedule and resolves the record through `TripOccupancyService.resolveScheduledOccurrence` and returns `200` with:

```json
{
  "occurrenceId": "59c410ee-af25-4c89-aad8-aa4e65c62632",
  "plannedTripId": "41ac6879-29e7-4aea-ab57-6b5bd78b2af4",
  "serviceDate": "2026-11-28",
  "scheduledDeparture": "2026-11-28T23:50:00Z",
  "scheduledArrival": "2026-11-29T00:15:00Z"
}
```

Return `400` for invalid input, `401` or `403` for denied access, and `404` for an unknown planned trip or one that does not run on the supplied service date. Retrying a valid request returns the same occurrence UUID. Call Core directly over the Compose service network. The proposed path is outside the current gateway's Core proxy routes. Leave it out of the public gateway and enforce authorisation in Core as well.

The Core endpoint for Ticketing resolves occurrences for an active line and schedule whose weekday matches the planned departure date. Core derives the two instants from the stop timetable in `Europe/Lisbon`, starting on the service date and advancing the local date when the stop time wraps past midnight in sequence order. A mismatch or missing usable timetable yields `TRIP_NOT_SCHEDULED`. The client requires both times and refuses an incomplete or reversed interval as a Core resolution failure. Date-specific holiday or special schedules and cancellations need an explicit policy. Apply the existing Core timeout and correlation conventions and forward the verified operator's staff token.

Ticketing checks new attempts against the scheduled window after locking the ticket and checking for replay and prior use. The window opens at departure minus 15 minutes and closes at last-stop arrival plus 30 minutes, inclusive. The server clock is also the source of the validation timestamp. The arrival margin is fixed and is based on the published timetable. An out-of-window attempt writes no ticket change, history or outbox event. Core can already have resolved the dated occurrence for that attempt. Previously accepted requests can be replayed after the window closes.

## 3. Ticket data and policy

Reuse the issued ticket's state, journey balance, `first_validated_at`, `expires_at` and `created_at`. Use an injected clock for deterministic policy tests. Treat a configured expiry as exclusive, so the ticket is invalid at the expiry instant.

| Ticket family | Proposed acceptance update |
|---|---|
| Single journey and 10 journeys | Consume exactly one journey. Start tracking first use on the first acceptance. Set the state to `ATIVO` while journeys remain or `ESGOTADO` at zero. For journey tickets without a stored expiry, derive the deadline from `created_at` plus 365 days (provisional, including already issued tickets). An existing stored deadline takes precedence. |
| Daily pass | On first acceptance, set `first_validated_at`, set expiry 24 hours later and change the state to `ATIVO`. Subsequent accepted uses preserve these timestamps. |
| Monthly pass | Activate on first acceptance and preserve the resulting timestamps on subsequent uses. Provisionally use a fixed duration of 30 days (720 hours) from first acceptance, not a calendar month. Preserve any already stored expiry. |

Refuse invalid use even if an elapsed ticket's persisted state has not yet been marked `EXPIRADO`. My Tickets derives the effective state and expiry at read time using the same expiry rule and existing UTC clock; `COMPRADO` and `ATIVO` become `EXPIRADO` at the deadline. Persisted `CANCELADO`, `ESGOTADO` and `EXPIRADO` take precedence. No database write or scheduled job is needed. Cancelled and exhausted tickets remain ineligible. Capacity has no effect on the verdict.

**Historical initial implementation boundary (TASK-TVL-05).** The validation rules take one instant from the caller so the upcoming acceptance service can use the same clock reading for ticket changes and accepted history. A journey-limited ticket uses the balance persisted at issuance, including older catalogue entries, and honours any stored expiry. Tickets without a stored expiry still need the team's maximum validity decision before release. An already activated pass honours its stored window. A first monthly activation is unavailable until its validity calculation is agreed. The rules leave the persisted state unchanged on rejection. The view of expired tickets was a review item at this checkpoint.

**Validity follow-up (TASK-TVL-05/09/11).** The provisional durations above are centralized in `Ticket` and `TicketValidationRules`. The derived journey deadline applies to both new and existing tickets with no stored expiry, without rewriting rows or modifying issuance. Changing that provisional duration later changes the derived deadline for such tickets; persisted deadlines, including activated passes, are not recalculated. The existing API response fields and frontend state labels are reused. Only the Ticketing policy and read projection change; acceptance history, outbox, Core and event contracts are unchanged. Team confirmation and execution of the new regression tests remain pending.

### Accepted validation history

Add a Flyway migration for `ticket_validations`. Reserve Ticketing `V4` for the outbox in PR #13 and verify migration numbering against the integration base before committing.

- `id` UUID primary key, reused as the event ID. `ticket_id` references the local `tickets` table.
- `occurrence_id` is the external Core UUID. Keep `planned_trip_id` and `service_date` as the canonical request fields for replay comparison. Use no cross-database foreign key.
- Store accepted outcome, validation instant and standard audit timestamps. Persist the verified operator UUID and key for idempotency.
- Enforce uniqueness for `(ticket_id, occurrence_id)` and `(operator_id, idempotency_key)`. Reuse the purchase flow's key constraints. Return a reason on a rejection. The initial design records accepted validations and leaves archival of rejected attempts out of scope.

## 4. Transaction and failure handling

1. Authenticate and validate input. Check whether the operator's key already identifies an accepted request. Return the stored result for the same canonical request or `409` for a different request. Rejections and temporary failures do not reserve a key in this proposal.
2. Resolve the occurrence before opening a Ticketing write transaction. On an unknown trip or Core outage, return the corresponding error before updating the ticket.
3. In one transaction, lock the ticket row, recheck the operator's accepted key and prior use of the occurrence, then evaluate eligibility at the current clock instant. Locking serialises concurrent attempts to consume the same ticket, including attempts for different trips.
4. For acceptance, insert the history row, update the ticket and call `ValidationEventOutbox.stageAcceptedValidation(validationId, occurrenceId, correlationId)`. A failure rolls back all three writes. If a concurrent insert wins a uniqueness constraint, end the failed transaction before querying the committed record to return the original result or the conflict.
5. After commit, reuse the draft publisher on exchange `ticketing.validation.events` with routing key `validation.accepted`. Version 1 carries `schemaVersion`, `validationId` and `occurrenceId`. The publisher retries if the broker is unavailable. Core applies the event idempotently.

**Implementation checkpoint (TASK-TVL-06).** The local transaction uses a pessimistic Ticket lock and PostgreSQL read-committed isolation. It reads the clock once and stores the instant at microsecond precision so a replay returns the same value. This increment brings in the existing V4 migration and `ValidationEventOutbox` from the supplied PR #13 without changes. This allows real PostgreSQL staging tests while the broker publisher and Core consumer are still pending integration.

```mermaid
sequenceDiagram
    participant Simulator
    participant Ticketing
    participant Core
    participant DB as Ticketing DB
    participant Broker as RabbitMQ
    Simulator->>Ticketing: Validate ticket for planned trip and service date
    Ticketing->>Core: Resolve dated occurrence
    Core-->>Ticketing: Occurrence UUID and scheduled times
    Note over Ticketing,DB: One transaction for accepted validation
    Ticketing->>DB: Lock ticket, save validation, update ticket, stage event
    DB-->>Ticketing: Commit
    Ticketing-->>Simulator: Accepted validation
    Ticketing->>Broker: Publish committed outbox event
    Broker->>Core: Apply accepted validation once
```

## 5. Verification plan

- Unit tests with a fixed clock cover daily pass activation, validity boundaries, exhausted and cancelled tickets and journey consumption.
- PostgreSQL integration tests cover duplicate keys, different keys for the same occurrence, concurrent attempts on the last journey and rollback if the outbox write fails. Exercise `400`, `401`, `403`, `404`, `409`, `422` and `503` responses at the relevant API boundary.
- Core tests cover repeated resolution, unknown trips and the original service date after midnight. A full Compose test calls the real validation API, observes the ticket update and checks that occupancy grows by one even after a request retry and message redelivery. Keep the full-trip scenario from the requirements. Use the repository's validation throughput target of about 20 validations per second for later PL7 evidence.

## 6. Decisions for review

| Decision | Proposal or question |
|---|---|
| Access model | Reuse the existing staff role for the simulator's first slice. Confirm whether a separate validator identity is expected. |
| Limited-journey validity | 365 fixed days from issuance for journey tickets without a stored expiry, provisionally implemented; confirm with the team. |
| Monthly validity | 30 fixed days from first acceptance, provisionally implemented; confirm with the team. |
| Expired state in My Tickets | Derive from the effective deadline at read time; preserve terminal states and avoid writes. Team review pending. |
| Core endpoint ownership | Keep occurrence resolution in Core and align where the small REST endpoint lands with PR #13. The acceptance transaction depends on the draft's outbox. |
| Retry response | Confirm the proposed `201` for the original acceptance, `200` on replay and `409` on reuse with a different payload. |
