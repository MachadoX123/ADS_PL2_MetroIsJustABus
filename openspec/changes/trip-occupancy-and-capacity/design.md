# Design

## Context

PR #13 delivered capacity management and dated occupancy in Core, and PR #15 connected accepted ticket validations in Ticketing to the occupancy event flow. This design describes the merged implementation and preserves the boundary between ticket acceptance and occupancy reporting.

## Decisions

### Capacity and dated occupancy in Core

- `planned_trips.capacity` stores the configured capacity. The staff operation checks the line, schedule and trip association and updates only a different value. A persisted zero represents capacity awaiting configuration.
- Core Flyway V16 creates `trip_occurrences` and `trip_occupancy_validations`. A unique constraint on `(planned_trip_id, service_date)` gives each dated service a stable ID. A validation UUID is the primary key of its occupancy record. Foreign keys restrict deletion of rows with recorded history.
- The internal resolver uses the published line and schedule, the scheduled weekday and the planned passing times. It calculates departure and arrival with the Europe/Lisbon service clock, including trips that pass midnight. Ticketing uses those instants for its validation window.
- A read counts accepted validation IDs for one occurrence. Repeating an ID for that occurrence is safe. A conflicting occurrence ID for an already recorded validation is rejected. The status derives full from positive capacity and count at or above the limit, and available seats from the difference with a floor of zero.

### HTTP contracts

| Operation | Access | Contract |
|---|---|---|
| `PUT /api/v1/lines/{lineId}/schedules/{scheduleId}/planned-trips/{plannedTripId}/capacity` | Staff | Accepts JSON with a positive integer `capacity`. Returns `plannedTripId` and `capacity`. |
| `PUT /api/v1/trip-occurrences/{plannedTripId}/{serviceDate}` | Staff-authorized caller from Ticketing | Resolves the occurrence and returns its UUID, trip ID, service date, scheduled departure and scheduled arrival. |
| `GET /api/v1/lines/{lineId}/trip-occupancy?serviceDate=YYYY-MM-DD` | Public | Accepts today or a future date in Lisbon. Returns the service date and per-trip `plannedTripId`, `capacity`, `availableSeats` and `full`. |
| `GET /api/v1/lines/{lineId}/staff/trip-occupancy?serviceDate=YYYY-MM-DD` | Staff | Accepts past dates as well. Adds `occupancy` to each trip. |

Malformed input returns 400. Protected operations return 401 for a missing or invalid session and 403 for a passenger role. An unknown resource, mismatched capacity hierarchy or unscheduled dated trip returns 404. The API uses the shared error envelope.

Both occupancy queries use active lines and schedules, set `Cache-Control: no-store` and read without creating an occurrence. If the occurrence is missing, the query returns configured capacity where available and null for count, available seats and full. A recorded occurrence with no validations has count zero. An unconfigured capacity leaves capacity, available seats and full null in the query view.

### Delivery and recovery

- Ticketing stages the accepted validation event in the same transaction as the acceptance using its Flyway V4 outbox. The relay publishes a persistent version 1 message to `ticketing.validation.events` with routing key `validation.accepted`. The JSON contains `schemaVersion`, `validationId` and `occurrenceId`. The AMQP message ID is the validation UUID. The relay carries the correlation header when available.
- The relay finalizes publication after a positive confirmation with no return. A broker outage or an unroutable message leaves the event pending. The Core consumer on `core.occupancy.validation-accepted` validates the envelope, applies the record in its own transaction and acknowledges after commit.
- The consumer tries up to three times on transient database or transaction failures. Invalid events and exhausted retries go to `core.occupancy.validation-accepted.dlq`. When the consumer recovers, pending events are processed. A replay uses the same validation ID and retains the deduplication behavior.
- The Ticketing flow includes the same outgoing event contract documented in the [Ticket Validation proposal](https://github.com/MachadoX123/ADS_PL2_MetroIsJustABus/pull/25).

### Schedules and staff dashboard

The **Trip Capacity & Occupancy** card opens the lines list. Staff then choose a line and its schedules. The schedules view initially queries today's service date in Lisbon, reloads on date changes or manual refresh and invalidates the available data after a capacity edit. The staff result, editor and historical date selection are role-aware. Schedule content stays available when occupancy retrieval fails.

## Validation to availability flow

```mermaid
sequenceDiagram
    actor Staff
    actor Passenger
    participant Ticketing
    participant Core
    participant RabbitMQ
    Staff->>Core: Set planned trip capacity
    Staff->>Ticketing: Validate a ticket for a trip and service date
    Ticketing->>Core: Resolve dated occurrence and timetable instants
    Core-->>Ticketing: Occurrence ID, departure and arrival
    Ticketing->>Ticketing: Commit acceptance and outbox row
    Ticketing-->>Staff: Return accepted validation
    Ticketing->>RabbitMQ: Publish ValidationAccepted
    RabbitMQ->>Core: Deliver accepted validation event
    Core->>Core: Insert distinct validation and commit
    Core-->>RabbitMQ: Acknowledge delivery
    Passenger->>Core: Read public availability for service date
    Core-->>Passenger: Capacity, available seats and full
```

## Risks and verification

The message contract is at least once, so duplicate application, the transaction boundary and recovery from unavailable services have integration coverage. Database checks cover the V15-to-V16 upgrade and preservation of existing timetable data. The role and date behavior has API tests and a Compose browser scenario. The [validation log](../../../.ai/sdd/specs/trip-occupancy-and-capacity/validation.md) contains the scenario and test identifiers, including the TVL-10 full-stack verification.
