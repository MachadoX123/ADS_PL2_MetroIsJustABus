# Proposal: Notifications & Subscriptions (RF-038 to RF-047)

## Why
MetroIsJustABus passengers currently consult network and schedule information but have no way to stay informed about changes that affect them. The project statement explicitly requires: *"Passengers should be able to control their subscriptions and notification preferences"* and *"MetroIsJustABus should determine which passengers are affected and notify them"* (Technical Description). Additionally, *"a failure of the notification functionality should not prevent passengers from consulting lines, stops, and schedules"* (Technical Description) and *"A notification capability implemented across an independent application boundary"* (Application and Architecture). This change implements the independent Notifications service and the subscription/notification capabilities that RF-038 through RF-047 define, all currently pending.

## What Changes
- **New Notifications Service (`DEV/services/notifications`)**: A standalone Spring Boot 3 service with its own `notifications_db`, consuming domain events (DisruptionCreated/Updated/Resolved, ScheduleChanged, OccupancyChanged) from RabbitMQ and exposing REST APIs for subscriptions, preferences, and in-app notification inbox.
- **Subscription Management (RF-038, RF-039, RF-040)**: Passengers can create, list, and cancel subscriptions targeting a line, stop, or recurring planned trip (RF-038); single daily occurrence subscriptions are a Could-have (RF-039).
- **Notification Preferences (RF-041)**: Passengers can set preferred channels (in-app, email) and event types (disruption, schedule change, occupancy).
- **Event-Driven Notification Dispatch (RF-042, RF-043, RF-044)**: On relevant events, the Notifications service determines affected passengers by matching subscriptions against the event target and dispatches notifications. Notifiable events are disruption create/update/resolve and schedule changes (RF-043); occupancy HIGH/FULL notifications are a Could-have (RF-044).
- **Multi-Channel Delivery (RF-045)**: In-app notifications (mandatory) stored in the notifications DB and retrievable via API; simulated email via Mailpit SMTP (test server). No push or SMS.
- **In-App Inbox (RF-046)**: Passengers can query received notifications via `GET /api/v1/notifications`.
- **At-Least-Once Delivery with Deduplication (RF-047)**: Delivery is at-least-once with deduplication keyed on (event, passenger, channel), limited retries, and a dead-letter queue for permanently failed deliveries.
- **Frontend Integration**: New pages in the React web app for managing subscriptions, notification preferences, and viewing the in-app inbox.

## Capabilities

### New Capabilities
- `notifications-subscriptions`: The Notifications service capability covering subscription CRUD, notification preferences, event-driven dispatch, multi-channel delivery, in-app inbox, and at-least-once delivery semantics. This becomes `specs/notifications-subscriptions/spec.md`.

### Modified Capabilities
- None. The existing `disruption-management` and `network-consultation` specs are not modified; the Notifications service consumes their events without changing their behavior.

## Impact
- **New service**: `DEV/services/notifications` (Spring Boot 3, Java 21, PostgreSQL `notifications_db`, Flyway, RabbitMQ, SMTP via Mailpit).
- **Docker Compose**: The `notifications` service and `notifications_db` are already declared in `docker-compose.yml`; this change fills in the implementation.
- **Core service**: Publishes domain events (`DisruptionCreated`, `DisruptionUpdated`, `DisruptionResolved`, `ScheduleChanged`) to RabbitMQ via transactional outbox.
- **Frontend**: New `features/notifications` module with subscription management, preferences, and inbox pages; navbar entry for authenticated passengers.
- **APIs**: New REST endpoints under `/api/v1/notifications/*` and `/api/v1/subscriptions/*` on the Notifications service.

## Out of Scope
- Push notifications and SMS channels (explicitly excluded by AS-14).
- Real-time GPS-based notifications.
- Notification templates with rich HTML (plain text only for email).
- Staff-facing notification management UI.
- Changes to the Core or Ticketing service internals beyond event publication.

## Traceability Matrix
| Requirement / Assumption | Project Statement Section & Quote | Change Element |
|---|---|---|
| RF-038, RF-039, AS-12 | *Technical Description*: "a passenger may be interested in a particular line, stop, or scheduled trip" | Subscription targets: line, stop, recurring planned trip; single occurrence (Could) |
| RF-040, RF-041, RF-046, AS-25 | *Technical Description*: "Passengers should be able to control their subscriptions and notification preferences." | Subscription CRUD, preferences API, in-app inbox API + frontend pages |
| RF-042, RF-043, AS-13 | *Technical Description*: "MetroIsJustABus should determine which passengers are affected and notify them." / "Changes made by operational staff may affect information already being used by passengers and may result in notifications being generated." | Event consumer matching subscriptions to event targets; notifiable events: disruption CRUD + schedule changes |
| RF-044, AS-13 | *Technical Description*: "Changes made by operational staff... may result in notifications being generated." | Occupancy HIGH/FULL notifications (Could) |
| RF-045, AS-14 | *Application and Architecture*: "A notification capability implemented across an independent application boundary;" | Standalone Notifications service; in-app (mandatory) + simulated email via Mailpit; no push/SMS |
| RF-047, AS-15 | *Technical Description*: "sending the same notification multiple times" | At-least-once delivery, dedup on (event, passenger, channel), limited retries, DLQ |
| RNF-004, AS-17 | *Technical Description*: "a failure of the notification functionality should not prevent passengers from consulting lines, stops, and schedules" | Notifications as independent service; failure isolation |
| AS-01, RP-002, RP-003 | *Application and Architecture*: "A core backend responsible for the main MetroIsJustABus information and functionality" / "independently deployable supporting components or services" | Third service (Core, Ticketing, Notifications) in distributed architecture |
| AS-30 | Ambiguity: which service owns subscriptions | Subscriptions belong to the Notifications service |
