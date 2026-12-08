# Technical Design: Ticket Validation (RF-027 to RF-032)

## 1. Architecture & Boundaries

- **Ticketing (`DEV/services/ticketing`)** owns the boarding verdict, ticket state, validation history and accepted-event outbox.
- **Core (`DEV/services/core`)** verifies the current operator identity, resolves dated occurrences and applies accepted events to occupancy. The dated resolver is called directly over the service network.
- **Validator simulator (`DEV/tools/validator-simulator`)** calls Ticketing through the gateway. **My Tickets** reads the effective state and validity through the existing passenger API.

## 2. Database Design (Flyway migrations in `ticketing_db`)

| Table | Data and constraints |
|---|---|
| `tickets` | Existing locally owned tickets, including state, balance, `first_validated_at`, `expires_at`, and `created_at`. Acceptance locks the ticket row. |
| `ticket_validations` | UUID PK, local ticket FK, Core occurrence UUID, planned trip UUID, departure service date, operator UUID, key, validation timestamp, outcome and audit timestamps. Unique pairs are `(ticket_id, occurrence_id)` and `(operator_id, idempotency_key)`. The outcome is `ACCEPTED`. |
| `validation_event_outbox` | Validation UUID as PK, occurrence UUID, optional correlation ID, timestamps, next publication attempt and publication time. |

Flyway applies `V4__create_validation_event_outbox.sql` and `V5__create_ticket_validations.sql`. The external trip, occurrence and user IDs remain UUID references. Core stores counted validation IDs as unique entries in `trip_occupancy_validations`.

## 3. Backend Design (Ticketing and Core)

- **Staff identity.** Ticketing verifies the JWT locally and checks the current user with Core before requiring the staff role. Core independently requires staff for the occurrence resolver.
- **Dated schedule.** Core checks the active line and schedule and the weekday of the supplied departure date. The ordered stop timetable provides scheduled departure and arrival in `Europe/Lisbon`. When a stop time wraps past midnight, the local date advances. The occurrence keeps the departure service date.
- **Boarding time.** Ticketing uses its UTC server clock. A new acceptance must be within the inclusive window from departure minus 15 minutes to last-stop arrival plus 30 minutes. Core can resolve a scheduled occurrence before Ticketing rejects a request for being outside that window.
- **Acceptance and concurrency.** Ticketing looks up an accepted key before resolving an occurrence, then rechecks it under the ticket lock. It checks prior use and eligibility, then applies the ticket update, stores the accepted history and stages the event in one local transaction. After a uniqueness conflict, the failed transaction ends before Ticketing checks for a concurrent committed acceptance. A refusal leaves the key available unless it already refers to an accepted request.
- **Ticket policies.** A stored expiry takes precedence and is exclusive. A journey ticket with no stored expiry uses 365 fixed days from issuance. The first accepted use of a daily or monthly pass sets expiry 24 hours or 30 fixed days later, respectively. Subsequent uses preserve the stored dates. My Tickets projects `EXPIRADO` at read time for expired `COMPRADO` or `ATIVO` tickets and preserves terminal states.

The Java services use feature packages, constructor injection and records for request, response and event data.

## 4. Event Contracts (RabbitMQ)

| Field | Contract |
|---|---|
| Exchange and routing key | `ticketing.validation.events` and `validation.accepted`. |
| Payload | JSON with `schemaVersion: 1`, `validationId` and `occurrenceId`. |
| Delivery metadata | Persistent message, AMQP message ID equal to `validationId` and optional `X-Correlation-ID`. |
| Consumer and dead-letter queues | `core.occupancy.validation-accepted` and `core.occupancy.validation-accepted.dlq`. |

## 5. API Conventions

| Route | Request | Result |
|---|---|---|
| `POST /api/v1/ticketing/validations` | Staff bearer JWT, non-blank `Idempotency-Key` up to 255 characters, optional `X-Correlation-ID`, and JSON `ticketId`, `plannedTripId` and ISO `serviceDate`. | `201` for a new acceptance or `200` for an accepted replay. Body contains `validationId`, `ticketId`, `occurrenceId`, `validatedAt` and `outcome`. |
| `PUT /api/v1/trip-occurrences/{plannedTripId}/{serviceDate}` | Internal Core request with the verified staff JWT, planned trip UUID and ISO departure date. | `200` with `occurrenceId`, `plannedTripId`, `serviceDate`, `scheduledDeparture` and `scheduledArrival`. |

## 6. Sequence Diagram: Validation and Occupancy

```mermaid
sequenceDiagram
    participant V as Validator simulator
    participant T as Ticketing
    participant C as Core
    participant DB as Ticketing DB
    participant B as RabbitMQ
    V->>T: Validate ticket, trip, departure date and key
    T->>C: Verify current staff identity
    T->>DB: Look up accepted key
    alt Identical accepted request
        T-->>V: 200 with stored acceptance
    else New request
        T->>C: Resolve scheduled occurrence
        alt Occurrence available
            C-->>T: Occurrence ID and scheduled times
            T->>DB: Lock and check ticket, key and prior use
            alt Eligible and committed
                T->>DB: Commit ticket, history and outbox together
                T-->>V: 201 with validation ID
                T->>B: Publish committed accepted event
                B->>C: Deliver event for occupancy
            else Validation rejected
                T-->>V: Error code and reason
            end
        else Resolution failed
            T-->>V: Trip or service error
        end
    end
```

## 7. Validator Simulator & My Tickets

The Python CLI uses an existing staff bearer token and a supplied or generated key. It prints the key before sending the request and shows the verdict or API error. A retry of an uncertain attempt reuses the same inputs and key. See the [simulator README](../../../DEV/tools/validator-simulator/README.md) for usage and exit codes.

My Tickets shows the passenger's updated balance and effective state and validity, including for previously issued tickets whose expiry is derived at read time.

## 8. Error Handling

Errors use `{"error":{"code":"...","message":"..."}}`.

| HTTP | Result |
|---|---|
| `400` | Missing or invalid fields, date or idempotency key. |
| `401`, `403` | Invalid or absent authentication, or an authenticated caller without the staff role. |
| `404` | `TICKET_NOT_FOUND`, `PLANNED_TRIP_NOT_FOUND` or `TRIP_NOT_SCHEDULED`. |
| `409` | `IDEMPOTENCY_KEY_REUSED` or `TICKET_ALREADY_USED_ON_OCCURRENCE`. |
| `422` | Ticket expired, cancelled or exhausted, or the new attempt is too early or too late. |
| `503` | Staff identity or occurrence resolution is unavailable, or an applicable ticket validity policy is missing. |

## 9. Delivery Guarantees & Operational Limitations

- Ticketing marks an outbox row as published after a broker acknowledgement for a routed message. Unsuccessful publication leaves it pending for retry. Core deduplicates by validation ID, retries transient database failures and sends permanently failed events to the dead-letter queue. The reported occupancy reflects capacity. Ticketing continues accepting otherwise eligible tickets on full trips.
- The timetable and validity numbers describe the policies merged in PR #15. The technical design history records the margins and durations as team confirmation items. Date-specific calendars and the interaction with cancellations are separate policy decisions.
- [The validation log](../../../.ai/sdd/specs/ticket-validation/validation.md) distinguishes historical Compose results from the targeted tests and live HTTP checks for the final 15-minute window.
