# Technical Design: Notifications & Subscriptions (RF-038 to RF-047)

## 1. Architecture & Boundaries
- **Notifications Service (`DEV/services/notifications`)**: Standalone Spring Boot 3 service (Java 21) with its own PostgreSQL `notifications_db`, consuming domain events from RabbitMQ and exposing REST APIs. This is the third independently deployable unit alongside Core and Ticketing (AS-01, RP-003).
- **Core Service (`DEV/services/core`)**: Publishes domain events (`DisruptionCreated`, `DisruptionUpdated`, `DisruptionResolved`, `ScheduleChanged`) to RabbitMQ via a transactional outbox pattern. No synchronous dependency on Notifications.
- **Frontend (`DEV/frontend`)**: New `features/notifications` module with pages for subscriptions, preferences, and inbox. All calls go through the Nginx gateway to the Notifications service.
- **Failure isolation (RNF-004)**: Notifications runs independently; its failure does not affect Core or Ticketing. Events accumulate in RabbitMQ until the consumer recovers.

## 2. Database Design (Flyway migrations in `notifications_db`)
All tables follow the convention: plural snake_case names, `id UUID PRIMARY KEY`, `created_at`, `updated_at`.

- **`subscriptions`**: `id`, `passenger_id UUID NOT NULL`, `target_type VARCHAR(20) NOT NULL` (LINE | STOP | TRIP | OCCURRENCE), `target_id UUID NOT NULL`, `occurrence_date DATE NULL` (for OCCURRENCE type), `active BOOLEAN DEFAULT true`, `created_at`, `updated_at`. Unique constraint on (`passenger_id`, `target_type`, `target_id`, `occurrence_date`).
- **`notification_preferences`**: `id`, `passenger_id UUID UNIQUE NOT NULL`, `channels JSONB NOT NULL` (e.g. `["IN_APP","EMAIL"]`), `event_types JSONB NOT NULL`, `created_at`, `updated_at`.
- **`notifications`**: `id`, `passenger_id UUID NOT NULL`, `event_id UUID NOT NULL`, `event_type VARCHAR(50) NOT NULL`, `channel VARCHAR(20) NOT NULL` (IN_APP | EMAIL), `title VARCHAR(255) NOT NULL`, `body TEXT NOT NULL`, `read_at TIMESTAMP NULL`, `created_at`, `updated_at`. Unique constraint on (`event_id`, `passenger_id`, `channel`) for deduplication (RF-047).
- **`notification_deliveries`**: `id`, `notification_id UUID NOT NULL`, `channel VARCHAR(20) NOT NULL`, `status VARCHAR(20) NOT NULL` (PENDING | SENT | FAILED | DLQ), `attempts INT DEFAULT 0`, `last_error TEXT NULL`, `created_at`, `updated_at`.
- **`dead_letter_queue`**: `id`, `notification_id UUID NOT NULL`, `channel VARCHAR(20) NOT NULL`, `failure_reason TEXT NOT NULL`, `failed_at TIMESTAMP NOT NULL`, `created_at`.

Migration files: `V1__create_subscriptions.sql`, `V2__create_notification_preferences.sql`, `V3__create_notifications.sql`, `V4__create_notification_deliveries.sql`, `V5__create_dead_letter_queue.sql`.

## 3. Backend Design (Notifications Service)
Package-by-feature under `com.metroisjustabus.notifications`, using Java records for DTOs and constructor injection.

- **`subscription/`**:
  - `SubscriptionController` at `/api/v1/subscriptions`:
    - `POST /api/v1/subscriptions` → create (201; 401 if unauthenticated; 409 if duplicate; 422 if invalid target)
    - `GET /api/v1/subscriptions` → list own (200)
    - `DELETE /api/v1/subscriptions/{id}` → cancel (204; 404 if not found or not owned)
  - `SubscriptionService`, `SubscriptionRepository`, DTOs: `CreateSubscriptionRequest`, `SubscriptionResponse`.
- **`preferences/`**:
  - `NotificationPreferencesController` at `/api/v1/notifications/preferences`:
    - `GET /api/v1/notifications/preferences` → get own (200)
    - `PUT /api/v1/notifications/preferences` → update (200; 401 if unauthenticated)
- **`inbox/`**:
  - `NotificationController` at `/api/v1/notifications`:
    - `GET /api/v1/notifications?unread=true` → list own (200)
    - `POST /api/v1/notifications/{id}/read` → mark read (200)
- **`event/`**:
  - `DomainEventConsumer` (RabbitMQ listener): consumes `DisruptionCreated`, `DisruptionUpdated`, `DisruptionResolved`, `ScheduleChanged`, `OccupancyChanged` events. For each event, queries subscriptions matching the event target, filters by passenger preferences, creates notifications, and dispatches via channels.
  - `NotificationDispatcher`: sends IN_APP (persist to `notifications` table) and EMAIL (SMTP via Mailpit). Implements dedup on (eventId, passengerId, channel), 3 retries with exponential backoff, then DLQ.
- **`security/`**:
  - `SecurityConfig`: JWT validation (shared secret with Core), all `/api/v1/**` endpoints require authentication. Extracts `passengerId` from JWT claims.
- **`exception/`**:
  - `GlobalExceptionHandler` with standard error shape: `{"error":{"code":"...","message":"..."}}`. HTTP codes: 400 VALIDATION_ERROR, 401 UNAUTHORIZED, 403 FORBIDDEN, 404 *_NOT_FOUND, 409 SUBSCRIPTION_ALREADY_EXISTS, 422 INVALID_TARGET.

## 4. Event Contracts (RabbitMQ)
Exchanges: `metro.events` (topic exchange). Routing keys:
- `disruption.created`, `disruption.updated`, `disruption.resolved`
- `schedule.changed`
- `occupancy.changed` (Could)

Event payload (JSON):
```json
{
  "eventId": "uuid",
  "eventType": "DISRUPTION_CREATED",
  "timestamp": "2026-12-03T10:00:00Z",
  "targetType": "LINE | STOP | TRIP",
  "targetId": "uuid",
  "lineId": "uuid (optional)",
  "stopIds": ["uuid"],
  "plannedTripId": "uuid (optional)",
  "details": { "...": "event-specific payload" }
}
```

## 5. API Conventions
All REST routes follow `/api/v1/<resource>` plural convention:
- `/api/v1/subscriptions` (POST, GET), `/api/v1/subscriptions/{id}` (DELETE)
- `/api/v1/notifications` (GET), `/api/v1/notifications/{id}/read` (POST)
- `/api/v1/notifications/preferences` (GET, PUT)
- `/api/v1/notifications/health` (GET, public)

## 6. Sequence Diagram: Disruption → Notification Flow
```mermaid
sequenceDiagram
    actor Staff
    participant Core as Core Service
    participant MQ as RabbitMQ
    participant Notif as Notifications Service
    participant DB as notifications_db
    participant Mailpit as Mailpit SMTP
    actor Passenger
    participant Web as React Web App

    Staff->>Core: POST /api/v1/disruptions (create)
    Core->>Core: Persist disruption + outbox event
    Core->>MQ: Publish DisruptionCreated event
    MQ->>Notif: Consume DisruptionCreated
    Notif->>DB: Query subscriptions matching target
    Notif->>DB: Filter by passenger preferences
    Notif->>DB: Insert notification (dedup on eventId+passengerId+channel)
    Notif->>DB: Create delivery record (IN_APP: SENT, EMAIL: PENDING)
    Notif->>Mailpit: Send email (if EMAIL enabled)
    Mailpit-->>Notif: SMTP 250 OK
    Notif->>DB: Update delivery status to SENT
    Passenger->>Web: Open inbox
    Web->>Notif: GET /api/v1/notifications (Bearer token)
    Notif-->>Web: 200 OK { notifications[] }
```

## 7. Sequence Diagram: Subscription Management
```mermaid
sequenceDiagram
    actor Passenger
    participant Web as React Web App
    participant Nginx as Nginx Gateway
    participant Notif as Notifications Service
    participant DB as notifications_db

    Passenger->>Web: Create subscription (line L)
    Web->>Nginx: POST /api/v1/subscriptions { targetType: "LINE", targetId: L }
    Nginx->>Notif: Forward with Bearer token
    Notif->>Notif: Validate JWT, extract passengerId
    Notif->>DB: Check duplicate (passengerId, LINE, L)
    Notif->>DB: INSERT subscription
    Notif-->>Web: 201 Created { subscription }
```

## 8. Frontend Design (`DEV/frontend`)
- **`src/features/notifications/`**:
  - `api/subscriptionsApi.ts`, `api/notificationsApi.ts` — TanStack Query hooks.
  - `components/SubscriptionList.tsx`, `SubscriptionForm.tsx`, `NotificationPreferencesForm.tsx`, `NotificationInbox.tsx`.
- **`src/pages/Subscriptions.tsx`**: Subscription management page at `/subscriptions` (RequireAuth).
- **`src/pages/Notifications.tsx`**: In-app inbox at `/notifications` (RequireAuth).
- **`src/components/Navbar.tsx`**: Add "Subscriptions" and "Notifications" links for authenticated passengers.

## 9. Error Handling
Standard error shape across all endpoints:
```json
{ "error": { "code": "SUBSCRIPTION_ALREADY_EXISTS", "message": "You are already subscribed to this target." } }
```
HTTP status mapping: 400 (validation), 401 (unauthenticated), 403 (forbidden), 404 (not found), 409 (conflict/duplicate), 422 (semantic validation).

## 10. Delivery Guarantees (RF-047)
- **At-least-once**: RabbitMQ consumer uses manual ACK; messages are requeued on failure.
- **Deduplication**: Unique constraint on `notifications(event_id, passenger_id, channel)`; duplicate inserts are caught and ignored.
- **Retries**: Up to 3 attempts with exponential backoff (1s, 5s, 25s) for transient failures (SMTP down, DB timeout).
- **Dead-letter**: After 3 failed attempts, the delivery record moves to `dead_letter_queue` with failure reason. A scheduled job can reprocess DLQ entries.
