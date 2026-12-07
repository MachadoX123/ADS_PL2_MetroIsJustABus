# Implementation & Validation Tasks: Notifications & Subscriptions (RF-038 to RF-047)

## 1. Database & Service Scaffold

- [x] 1.1 Flyway migrations for notifications_db (V1–V5: subscriptions, notification_preferences, notifications, notification_deliveries, dead_letter_queue)
  - **Type:** Database | **Repository:** `DEV/services/notifications` | **Area:** Migrations | **Traceability:** RF-038, RF-040, RF-041, RF-046, RF-047 | **Dependencies:** None
  - **Completion:** All 5 migrations parse cleanly; `subscriptions` has unique constraint on (passenger_id, target_type, target_id, occurrence_date); `notifications` has unique constraint on (event_id, passenger_id, channel).

- [x] 1.2 Notifications service pom.xml dependencies (Spring Data JPA, PostgreSQL driver, Flyway, RabbitMQ, Spring Mail, JWT)
  - **Type:** Backend | **Repository:** `DEV/services/notifications` | **Area:** Build Configuration | **Traceability:** RP-003, RNF-014 | **Dependencies:** None
  - **Completion:** `mvn compile` succeeds with all required dependencies resolved.

- [x] 1.3 Notifications service application config (datasource, RabbitMQ, SMTP, JWT secret) and SecurityConfig with JWT filter
  - **Type:** Backend | **Repository:** `DEV/services/notifications` | **Area:** Configuration & Security | **Traceability:** RNF-009, AS-19 | **Dependencies:** 1.2
  - **Completion:** Service starts, health endpoint responds 200; unauthenticated request to `/api/v1/subscriptions` returns 401.

## 2. Subscription Management (RF-038, RF-039, RF-040)

- [x] 2.1 Subscription domain model, repository, and service (create, list, cancel)
  - **Type:** Backend | **Repository:** `DEV/services/notifications` | **Area:** `subscription/` package | **Traceability:** RF-038, RF-039, RF-040 | **Dependencies:** 1.1, 1.3
  - **Completion:** Unit tests pass: `SubscriptionService_createSubscription_Success`, `SubscriptionService_createDuplicateSubscription_Returns409`, `SubscriptionService_listSubscriptions_ReturnsOnlyOwn`, `SubscriptionService_cancelSubscription_Success`, `SubscriptionService_cancelOtherPassengerSubscription_Returns404`.

- [x] 2.2 SubscriptionController REST endpoints (POST/GET/DELETE /api/v1/subscriptions)
  - **Type:** Backend | **Repository:** `DEV/services/notifications` | **Area:** `subscription/` package | **Traceability:** RF-038, RF-040 | **Dependencies:** 2.1
  - **Completion:** Integration tests pass: `SubscriptionController_createSubscription_Returns201`, `SubscriptionController_unauthenticated_Returns401`, `SubscriptionController_duplicate_Returns409`, `SubscriptionController_invalidTarget_Returns422`.

## 3. Notification Preferences (RF-041)

- [x] 3.1 Notification preferences domain, repository, service, and controller (GET/PUT /api/v1/notifications/preferences)
  - **Type:** Backend | **Repository:** `DEV/services/notifications` | **Area:** `preferences/` package | **Traceability:** RF-041 | **Dependencies:** 1.1, 1.3
  - **Completion:** Unit + integration tests pass: `PreferencesService_getPreferences_ReturnsDefaults`, `PreferencesService_updatePreferences_PersistsChannelsAndEventTypes`, `PreferencesController_unauthenticated_Returns401`.

## 4. Event Consumption & Notification Dispatch (RF-042, RF-043, RF-044)

- [x] 4.1 Domain event DTOs and RabbitMQ consumer for DisruptionCreated/Updated/Resolved, ScheduleChanged, OccupancyChanged
  - **Type:** Backend | **Repository:** `DEV/services/notifications` | **Area:** `event/` package | **Traceability:** RF-042, RF-043, RF-044, RNF-005 | **Dependencies:** 1.2, 1.3
  - **Completion:** Unit tests pass: `DomainEventConsumer_processDisruptionCreated_MatchesLineSubscriptions`, `DomainEventConsumer_processScheduleChanged_MatchesTripSubscriptions`, `DomainEventConsumer_noMatchingSubscription_NoNotification`.

- [x] 4.2 Notification matching engine: query subscriptions by event target, filter by preferences, create notifications with dedup
  - **Type:** Backend | **Repository:** `DEV/services/notifications` | **Area:** `event/` package | **Traceability:** RF-042, RF-043, RF-047 | **Dependencies:** 2.1, 3.1, 4.1
  - **Completion:** Unit tests pass: `NotificationMatchingEngine_dedupOnEventPassengerChannel`, `NotificationMatchingEngine_respectsDisabledEventTypes`, `NotificationMatchingEngine_createsInAppNotification`.

- [x] 4.3 Notification dispatcher with IN_APP and EMAIL channels, 3 retries with backoff, DLQ on permanent failure
  - **Type:** Backend | **Repository:** `DEV/services/notifications` | **Area:** `event/` package | **Traceability:** RF-045, RF-047, AS-15 | **Dependencies:** 4.2
  - **Completion:** Unit tests pass: `NotificationDispatcher_sendInApp_PersistsNotification`, `NotificationDispatcher_sendEmailViaSmtp_Success`, `NotificationDispatcher_retryOnFailure_UpTo3Attempts`, `NotificationDispatcher_permanentFailure_MovesToDLQ`.

## 5. In-App Inbox (RF-046)

- [x] 5.1 NotificationController REST endpoints (GET /api/v1/notifications, POST /api/v1/notifications/{id}/read)
  - **Type:** Backend | **Repository:** `DEV/services/notifications` | **Area:** `inbox/` package | **Traceability:** RF-046 | **Dependencies:** 4.2, 1.3
  - **Completion:** Integration tests pass: `NotificationController_listNotifications_ReturnsOwnOnly`, `NotificationController_filterUnread_ReturnsOnlyUnread`, `NotificationController_markAsRead_SetsReadAt`, `NotificationController_unauthenticated_Returns401`.

## 6. Core Service Event Publication

- [x] 6.1 Transactional outbox + RabbitMQ publisher in Core for DisruptionCreated/Updated/Resolved and ScheduleChanged events
  - **Type:** Backend | **Repository:** `DEV/services/core` | **Area:** Event publishing | **Traceability:** RF-043, RF-053, RNF-008 | **Dependencies:** None (parallel with Notifications work)
  - **Completion:** Unit tests pass: `DisruptionEventPublisher_publishesDisruptionCreatedEvent`, `OutboxRelay_publishesPendingEvents`. Events visible in RabbitMQ management UI.

## 7. Frontend (DEV/frontend)

- [x] 7.1 Notifications API client and TanStack Query hooks (subscriptions, preferences, inbox)
  - **Type:** Frontend | **Repository:** `DEV/frontend` | **Area:** `features/notifications/api/` | **Traceability:** RF-040, RF-041, RF-046 | **Dependencies:** None
  - **Completion:** `npm run build` passes; hooks typed correctly.

- [x] 7.2 Subscription management page (`/subscriptions`) with create/list/cancel UI
  - **Type:** Frontend | **Repository:** `DEV/frontend` | **Area:** `features/notifications/components/` + `pages/Subscriptions.tsx` | **Traceability:** RF-038, RF-039, RF-040 | **Dependencies:** 7.1
  - **Completion:** Vitest unit tests pass; page renders subscription list and form; `npm run build` succeeds.

- [x] 7.3 Notification preferences form and in-app inbox page (`/notifications`)
  - **Type:** Frontend | **Repository:** `DEV/frontend` | **Area:** `features/notifications/components/` + `pages/Notifications.tsx` | **Traceability:** RF-041, RF-046 | **Dependencies:** 7.1
  - **Completion:** Vitest unit tests pass; preferences form saves channels/event types; inbox shows notifications with read/unread toggle.

- [x] 7.4 Navbar links for authenticated passengers and route guards (RequireAuth)
  - **Type:** Frontend | **Repository:** `DEV/frontend` | **Area:** `components/Navbar.tsx` + `App.tsx` | **Traceability:** AS-02, AS-19 | **Dependencies:** 7.2, 7.3
  - **Completion:** Navbar shows "Subscriptions" and "Notifications" for authenticated users only; routes guarded by `RequireAuth`.

## 8. Integration & E2E Tests

- [x] 8.1 Backend integration tests for full notification flow (event → subscription match → notification → delivery)
  - **Type:** Test | **Repository:** `DEV/services/notifications` | **Area:** Integration tests | **Traceability:** RF-042, RF-043, RF-047, RP-006 | **Dependencies:** 4.3, 5.1
  - **Completion:** `mvn test` passes all integration tests covering end-to-end event-to-notification flow.

- [x] 8.2 Frontend E2E tests (Playwright) for subscription CRUD and notification inbox
  - **Type:** Test | **Repository:** `DEV/frontend` | **Area:** `e2e/notifications.spec.ts` | **Traceability:** RF-040, RF-046, RP-007 | **Dependencies:** 7.4
  - **Completion:** E2E spec passes in Docker Compose environment.

- [x] 8.3 Failure isolation test: Notifications down does not affect Core/Ticketing
  - **Type:** Test | **Repository:** `tests/` | **Area:** System tests | **Traceability:** RNF-004, AS-17, RP-010 | **Dependencies:** 6.1, 8.1
  - **Completion:** System test verifies Core consultation and ticket purchase succeed while Notifications container is stopped.

## 9. Documentation & Requirements Update

- [x] 9.1 Update `REQ/REQUISITOS.md` marking RF-038 to RF-047 as implemented and log AI interactions
  - **Type:** Documentation | **Repository:** Root | **Area:** SDD & Requirements | **Traceability:** RP-028, RP-030 | **Dependencies:** 8.3
  - **Completion:** REQUISITOS.md updated; `.ai/sdd/specs/notifications-subscriptions/ai-interaction-log.md` and `.ai/ai-interaction-log.md` populated.
