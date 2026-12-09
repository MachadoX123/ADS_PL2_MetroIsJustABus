# Design

## Context

The release baseline is `fa1f457`, including ticket validation from PR #15 and notifications from PR #22. Core provides public network and schedule queries, the capacity editor and disruption management. Ticketing provides the public catalogue and freezes the amount when it claims a purchase. The frontend provides the protected staff dashboard. The report uses accepted validation records, and notifications use the Core outbox contract and the Notifications consumer.

## Goals and boundaries

Core owns the network and timetable. Ticketing owns the catalogue, sales snapshots and validation activity. Notifications owns passenger subscriptions, preferences and delivery. Keep these boundaries through versioned REST and RabbitMQ contracts. Use the existing staff workspace and passenger views.

## Decisions

### Network and timetable

- Add forward Flyway migrations for the active flags of stops and planned trips, backfilled to active. Reuse the flags already present on lines and schedules. Public lists, searches and details filter inactive resources and descendants of inactive parents. Staff queries include both active and inactive records.
- Preserve the IDs of lines, stops, schedules, planned trips and dated occurrences. Keep a trip under its original schedule and line so historical filtering remains stable. Manage the route sequence through `line_stops` and expected stop times through `daily_occurrences`. Dated occurrence identity remains in `trip_occurrences`.
- In a Core write transaction, validate and serialize edits to the same line and its schedules and trips. Acquire line locks in a stable order for operations affecting multiple lines. Validate the whole replacement list before writing it and apply it in the same transaction. Use the existing database uniqueness for stops and positions.
- Compare the proposed route with the stops and relative order used by each effectively active trip. If a stop or order would change for a trip, return the conflicting IDs and keep the previous route. The operator can edit or deactivate those trips, then repeat the route change. A stop used by any active line must be removed from those routes before deactivation.
- In the RF-048 increment, trips on active schedules participate in route checks while their line is active. Reactivating a line validates the stops and sequences of its active schedules. Return trip numbers and schedule IDs on conflicts so staff can identify the trips. The timetable controls for adjusting or deactivating those trips are part of RF-049.
- A new or explicitly reordered trip uses a subsequence of its line's stops in its selected direction, with unique stop IDs. Migration `V15` seeds some `INBOUND` trips with the forward sequence. A time or metadata edit that keeps a stored sequence can preserve that sequence. Route edits compare the relative order against the stored line before the edit so existing trips remain editable without a bulk data rewrite.
- Operational visibility follows the active state of parents. Check consistency on creation and reactivation. Reactivating a trip validates its stops and direction against the current line sequence. Reuse the capacity service for existing trip capacity changes. A new trip requires a positive capacity.
- RF-049 adds the trip active flag in V19 and uses explicit PostgreSQL enum casts in timetable writes. Timetable and route writers take the same line lock before validating. The operational reads and route conflicts use the effective state of line, schedule and trip. Staff timetable lists include inactive plans and the recorded occurrences and occupancy stay linked to their original trip.

### Catalogue and reporting

- Ticketing edits only the existing type's name, fare and availability. Keep the existing two-decimal price representation and currency, code, journey limit and validity policy. Use the existing `amount_snapshot` and `currency_snapshot` for claimed purchases and keep issued tickets usable after a type is made unavailable.
- RF-050 uses the four types seeded in V3. The staff PATCH accepts any subset of `name`, `price` and `available`, with a decimal string from `0.01` to `99999999.99` and up to two fractional digits. The minimum follows the payment simulator's positive amount requirement. Ticketing locks the edited row while applying the supplied fields and returns the saved entry with `available`.
- The passenger checkout uses `POST /api/v1/ticketing/purchases/checkout` with the passenger JWT, `Idempotency-Key` and `ticketTypeId`. `REPLAY` reads the existing purchase and returns its recorded fare or `404 PURCHASE_NOT_FOUND`. `CONFIRM` sends `expectedFare` with the displayed decimal `amount` and `currency`. Ticketing checks existing purchases first and compares the confirmed fare with the locked catalogue row before creating a claim. A mismatch returns `409 FARE_CHANGED` before payment. After either error the checkout refreshes the catalogue and requires explicit confirmation using the same key. `POST /api/v1/ticketing/purchases` serves existing API clients.
- Query `ticket_validations` from PR #15 joined to Ticketing's own `tickets` and `ticket_types`. When a line filter is supplied, use a protected Core read of all its trip IDs, including inactive trips. Forward the staff bearer token and correlation ID. Fail the affected report with HTTP 503 when the lookup is unavailable and avoid returning incomplete totals.
- Filter by `validated_at` on a half-open interval, including `from` and excluding `to`. Intersect the other filters. Order rows by validation time and ID descending. Return a validation count and a distinct-ticket count before pagination, from the same database snapshot as the page. Return validation ID, time, planned trip ID, service date and type in each entry. Exclude passenger and operator identities from the report.
- Default the staff screen to the last seven calendar days in Europe/Lisbon, including the current day. Convert the selected dates to instants for the API. Use the same staff line, trip and catalogue reads to provide named filter choices.
- RF-052 reads the validation history from the PR #15 migration V5. The local integration uses `6017a3681a7f8ad0e65e77ee9248ebce7113027a`. Core includes inactive lines, schedules and trips in its historical lookup. Ticketing completes that lookup before opening a read-only PostgreSQL repeatable-read transaction for the totals and page. Combining a line and trip outside that line results in an empty report. An out-of-range page retains the totals for the full selection.
- The report accepts inclusive Lisbon calendar dates in the staff workspace and queries up to the following midnight. It displays the current ticket type name and the planned trip label when available from the line lookup. Staff use line selection to load trip choices and applying filters resets pagination.

### Passenger updates and notifications

- Reuse public Core and Ticketing reads. Keep their response shapes, update their active-record filtering and invalidate affected queries after a successful staff update. Passenger screens fetch again on re-entry, reload or focus for the affected data. Let existing disruption and occupancy state rules render the resulting views.
- Use the Core transactional outbox and the event contracts from issue #19. Persist a versioned `ScheduleChanged` event when a staff write changes the published timetable. Use the before/after union of affected line, stop and trip identities so subscribers affected by a removal or retirement remain eligible. Skip no-op edits and edits confined to inactive drafts. Reuse the publisher for disruption creation, updates and resolution, with one event per effective state change.
- Persist the domain change and its outbox event together. Publish after commit using the event's stable ID and `X-Correlation-ID`. Source metadata and target identities belong in the shared event contract. The Notifications service matches subscriptions and applies channel preferences and deduplication. Use the shared event and audience representation to cover multi-trip schedule changes.
- Confirm the checked-in contracts and migration versions after integrating PR #15 and the change for issue #19. Integrate the schedule producer with the shared outbox, using one publisher path per event. Validate delivery against the real Notifications service and its recovery behavior.

## REST and frontend

| API | Input and output |
|---|---|
| `GET`, `POST /api/v1/staff/{lines,stops}` and `PATCH /api/v1/staff/{lines,stops}/{id}` | List including inactive. Create and edit names, descriptions and active state, plus latitude and longitude for stops. The line creation request accepts its ordered stop IDs. Return the resource and ID. |
| `GET`, `PUT /api/v1/staff/lines/{lineId}/stops` | Read or replace the complete ordered stop list by ID. Return the persisted order. On a conflict use `error.details.conflictingTrips` for IDs and labels alongside the existing error code and message. |
| `GET`, `POST /api/v1/staff/lines/{lineId}/schedules` and `PATCH /api/v1/staff/lines/{lineId}/schedules/{scheduleId}` | List, add and update schedule name, day, operating condition and active state. Return the schedule with its parent line. |
| `GET`, `POST /api/v1/staff/lines/{lineId}/schedules/{scheduleId}/planned-trips` and `PATCH /api/v1/staff/lines/{lineId}/schedules/{scheduleId}/planned-trips/{plannedTripId}` | List, add and update trip number, direction, active state and ordered `stopTimes` of `{stopId, expectedTime}`. Creation also accepts capacity. Return the planned trip and its plan data. Check both parent IDs on item writes. Use the existing capacity PUT for a subsequent capacity edit. |
| `GET /api/v1/staff/lines/{lineId}/planned-trips` | Return the line's planned trip `id`, `label` and effective `isActive` across all schedules, including inactive records. |
| `GET /api/v1/ticketing/staff/ticket-types` and `PATCH /api/v1/ticketing/staff/ticket-types/{id}` | List the four types, including unavailable types. Update name, price and availability. Return the resulting catalogue entry. |
| `GET /api/v1/ticketing/staff/validation-activity` | Required UTC `from` and `to`. Optional `lineId`, `plannedTripId`, `ticketTypeId`, `page` and `size`. Pagination is zero-based with size 50 by default and a cap of 100. Return `items`, `page`, `size`, `totalValidations` and `distinctTickets`. Each item carries `validationId`, `validatedAt`, `plannedTripId`, `serviceDate`, `ticketTypeId`, `ticketTypeCode` and `ticketTypeName`. |

Use Java request and response DTOs, Jakarta validation and the shared JSON error shape. Use 201 for creates and 200 for reads and updates. Use 400 for malformed requests or invalid field formats, 401 and 403 for authorization, 404 for missing resources or incompatible parents, 409 for conflicting references, and 422 for a validly formatted input that violates route or trip rules. Use the existing gateway prefixes and enforce `STAFF` in the owning service. Keep public GET and passenger purchase authorization in place.

For RF-048, the active state is `isActive` and defaults to true on creation. A PATCH updates the supplied values and an empty description clears it. The route body is `{ "stopIds": [...] }`. A duplicate, unknown or inactive stop in this list returns 422. An empty list is valid when removing the order would affect no active trip.

RF-049 uses the same `isActive` default. A trip PATCH accepts the ordered `stopTimes` as a single update. Passing times use the existing whole-second local time precision. The staff conflict link opens the selected line, schedule and trip in a new tab so the operator can retry the original draft.

Link the existing Network & Schedules card to `/staff/network`, with navigation to `/staff/schedules` and links to the trips identified in a conflict. Link Ticket Catalogue to `/staff/ticket-catalogue` and add a Validation Activity entry for `/staff/reports`. Use `RequireStaff`, the existing disruption and capacity entries, TanStack Query for server state, and Zod for response parsing.

RF-051 adds `/staff/disruptions/{id}/edit` to the existing staff workflow from PR #17. The shared form pre-fills the active disruption and sends a partial PATCH for the message, time window and target fields allowed by its current scope. It keeps existing targets visible when they have been retired and sends a replacement trip ID after staff choose a line and trip. Form times use the browser's local time and are sent as UTC instants. Omitted times keep their stored values. Core checks the resulting time window and stop selection and uses the same row lock for updates and resolution. A PATCH arriving after resolution receives the existing 409 response.

## RF-053 passenger propagation

Passenger network, timetable, capacity and disruption queries refetch on return to the view or window focus. Staff disruption mutations also invalidate the affected public query families in the same browser session. Catalogue reads keep the existing refresh behavior.

Core writes operational events to the same PostgreSQL transaction as the staff change. Schedule and planned-trip writes compare the published state and record the affected targets before and after the change. The legacy schedule PATCH delegates to the staff timetable service and checks ownership before mutation. Activating or retiring a line also records changes to its effective timetable. Disruption creation, changes and resolution record the affected scope, with both sides of a retargeted disruption. Repeated resolution and effective no-op edits produce no extra events. Fare and capacity changes propagate through refreshed public data.

The version 2 event retains the legacy target fields and adds `lineIds`, `plannedTripIds`, `occurrenceImpact`, `sourceId` and `correlationId`. Each occurrence impact records the trip, published weekday and inclusive service-date bounds in Europe/Lisbon. For a disruption, Core compares the trip's scheduled departure and arrival with the effective disruption window starting at the later of the change and the configured start. It uses the departure dates of overlapping occurrences and the same stop-time rollover as ticket validation. The recurring targets remain in `plannedTripIds`, including when the window covers no dated occurrence for a trip. Notifications consumes old and new envelopes, matches the impact against active subscriptions created by the time of the change, applies the passenger preferences and uses the existing per-event, passenger and channel deduplication.

The relay reads committed outbox rows in bounded batches under individual row locks. It sends persistent messages with a stable event ID and only marks a row published once RabbitMQ confirms routing. Unroutable and unconfirmed messages remain pending. A stopped Notifications consumer can recover messages from its durable queue.

The Core migration sequence preserves the merged V17 outbox and applies the stop and trip active flags as V18 and V19. Verify a fresh schema and an upgrade from V17 with existing route, occurrence, occupancy and outbox data. The occurrence resolver uses the published trip, schedule and line state with the validation calendar and time window from PR #15. The report uses accepted history after a trip is retired.

## Cross-service flows

```mermaid
sequenceDiagram
    actor Staff
    actor Passenger
    participant Core
    participant RabbitMQ
    participant Notifications
    Staff->>Core: Save a published trip change
    Core->>Core: Commit trip changes and outbox event
    Core-->>Staff: Return saved trip
    Passenger->>Core: Fetch trip details
    Core-->>Passenger: Return updated details
    Core->>RabbitMQ: Publish ScheduleChanged
    RabbitMQ->>Notifications: Deliver event
    Notifications->>Notifications: Match subscriptions, apply preferences and deduplicate
    Passenger->>Notifications: Read inbox
```

```mermaid
sequenceDiagram
    actor Staff
    participant Ticketing
    participant Core
    Staff->>Ticketing: Request activity with a line filter
    Ticketing->>Core: Find trip IDs for the line
    Core-->>Ticketing: Return active and inactive IDs
    Ticketing->>Ticketing: Filter validations and calculate totals
    Ticketing-->>Staff: Return report page and counts
```

## Risks and verification

The timetable editor must work with existing seeded inbound stop sequences and historic references. Exercise a fresh database and an upgrade from the merged schema. A change to fares during a purchase must keep the original snapshot. A stopped broker or Notifications service must allow normal staff saves and public reads to continue. Test authorization at the owning API and through the gateway. Confirm all cross-service contracts in an isolated Compose stack once the dependencies are integrated.
