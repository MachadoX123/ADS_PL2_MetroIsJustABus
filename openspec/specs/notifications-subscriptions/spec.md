# Spec Delta: Notifications & Subscriptions

## Purpose
Enables passengers to subscribe to transit lines, stops, or recurring planned trips, manage notification preferences, and receive in-app and email notifications when relevant events (disruptions, schedule changes, occupancy alerts) affect their subscribed targets. Delivery is at-least-once with deduplication, limited retries, and a dead-letter queue.

## ADDED Requirements

### Requirement: Passenger can subscribe to a line, stop, or recurring planned trip (RF-038)

The system SHALL allow an authenticated passenger to create a subscription targeting exactly one of: a line (LINE), a stop (STOP), or a recurring planned trip (TRIP). Each subscription SHALL belong to the authenticated passenger and SHALL be persisted in the notifications database.

#### Scenario: Passenger subscribes to a line
- **WHEN** an authenticated passenger submits `POST /api/v1/subscriptions` with `targetType: "LINE"` and a valid `lineId`
- **THEN** the system returns HTTP 201 Created with the subscription including a unique ID, the passenger ID, target type, target ID, and `createdAt` timestamp

#### Scenario: Passenger subscribes to a stop
- **WHEN** an authenticated passenger submits `POST /api/v1/subscriptions` with `targetType: "STOP"` and a valid `stopId`
- **THEN** the system returns HTTP 201 Created with the subscription details

#### Scenario: Passenger subscribes to a recurring planned trip
- **WHEN** an authenticated passenger submits `POST /api/v1/subscriptions` with `targetType: "TRIP"` and a valid `plannedTripId`
- **THEN** the system returns HTTP 201 Created with the subscription targeting that planned trip

#### Scenario: Unauthenticated user attempts to create a subscription
- **WHEN** an unauthenticated user submits `POST /api/v1/subscriptions`
- **THEN** the system returns HTTP 401 Unauthorized with error code `UNAUTHORIZED`

#### Scenario: Duplicate subscription is rejected
- **WHEN** an authenticated passenger submits `POST /api/v1/subscriptions` with a target they already subscribed to
- **THEN** the system returns HTTP 409 Conflict with error code `SUBSCRIPTION_ALREADY_EXISTS`

#### Scenario: Invalid target ID returns 422
- **WHEN** an authenticated passenger submits `POST /api/v1/subscriptions` with a non-existent `lineId`, `stopId`, or `plannedTripId`
- **THEN** the system returns HTTP 422 Unprocessable Entity with error code `INVALID_TARGET`

---

### Requirement: Passenger can subscribe to a single daily occurrence (RF-039, Could)

The system SHALL allow an authenticated passenger to create a subscription targeting a specific daily occurrence by providing a `plannedTripId` and a `date`.

#### Scenario: Passenger subscribes to a specific daily occurrence
- **WHEN** an authenticated passenger submits `POST /api/v1/subscriptions` with `targetType: "OCCURRENCE"`, a valid `plannedTripId`, and a `date` in ISO format
- **THEN** the system returns HTTP 201 Created with the subscription including the specific date

---

### Requirement: Passenger can list and cancel subscriptions (RF-040)

The system SHALL allow an authenticated passenger to list all their active subscriptions via `GET /api/v1/subscriptions` and to cancel a subscription via `DELETE /api/v1/subscriptions/{id}`.

#### Scenario: Passenger lists own subscriptions
- **WHEN** an authenticated passenger requests `GET /api/v1/subscriptions`
- **THEN** the system returns HTTP 200 OK with a list of all subscriptions belonging to that passenger

#### Scenario: Passenger cannot see other passengers' subscriptions
- **WHEN** an authenticated passenger requests `GET /api/v1/subscriptions`
- **THEN** the response contains only subscriptions whose `passengerId` matches the authenticated user

#### Scenario: Passenger cancels a subscription
- **WHEN** an authenticated passenger submits `DELETE /api/v1/subscriptions/{id}` for their own subscription
- **THEN** the system returns HTTP 204 No Content and the subscription is no longer active

#### Scenario: Passenger attempts to cancel another passenger's subscription
- **WHEN** an authenticated passenger submits `DELETE /api/v1/subscriptions/{id}` for a subscription belonging to a different passenger
- **THEN** the system returns HTTP 404 Not Found with error code `SUBSCRIPTION_NOT_FOUND`

#### Scenario: Cancel non-existent subscription returns 404
- **WHEN** an authenticated passenger submits `DELETE /api/v1/subscriptions/{nonExistentId}`
- **THEN** the system returns HTTP 404 Not Found with error code `SUBSCRIPTION_NOT_FOUND`

---

### Requirement: Passenger can manage notification preferences (RF-041)

The system SHALL allow an authenticated passenger to set notification preferences specifying which channels (IN_APP, EMAIL) and which event types (DISRUPTION_CREATED, DISRUPTION_UPDATED, DISRUPTION_RESOLVED, SCHEDULE_CHANGED, OCCUPANCY_ALERT) they want to receive notifications for.

#### Scenario: Passenger sets channel preferences
- **WHEN** an authenticated passenger submits `PUT /api/v1/notifications/preferences` with `channels: ["IN_APP", "EMAIL"]` and `eventTypes: ["DISRUPTION_CREATED", "DISRUPTION_RESOLVED"]`
- **THEN** the system returns HTTP 200 OK with the saved preferences

#### Scenario: Passenger retrieves own preferences
- **WHEN** an authenticated passenger requests `GET /api/v1/notifications/preferences`
- **THEN** the system returns HTTP 200 OK with the passenger's current preferences (default: IN_APP only, all event types enabled)

#### Scenario: Unauthenticated user attempts to set preferences
- **WHEN** an unauthenticated user submits `PUT /api/v1/notifications/preferences`
- **THEN** the system returns HTTP 401 Unauthorized

---

### Requirement: System determines affected passengers and dispatches notifications on relevant events (RF-042, RF-043)

The system SHALL consume domain events (DisruptionCreated, DisruptionUpdated, DisruptionResolved, ScheduleChanged) from the message broker, match them against active subscriptions, and generate notifications for each affected passenger.

#### Scenario: Disruption created on a subscribed line notifies subscribers
- **WHEN** a `DisruptionCreated` event is published for line L and passenger P has an active LINE subscription for L
- **THEN** the system creates an IN_APP notification for P with the disruption details

#### Scenario: Disruption resolved on a subscribed stop notifies subscribers
- **WHEN** a `DisruptionResolved` event is published for stop S and passenger P has an active STOP subscription for S
- **THEN** the system creates an IN_APP notification for P indicating the disruption is resolved

#### Scenario: Schedule change on a subscribed trip notifies subscribers
- **WHEN** a `ScheduleChanged` event is published for planned trip T and passenger P has an active TRIP subscription for T
- **THEN** the system creates an IN_APP notification for P with the schedule change details

#### Scenario: Event on non-subscribed target does not notify
- **WHEN** a `DisruptionCreated` event is published for line L and passenger P has no subscription for L or any of its stops
- **THEN** no notification is created for P

#### Scenario: Passenger with disabled event type does not receive that notification
- **WHEN** a `DisruptionCreated` event matches passenger P's subscription but P's preferences exclude `DISRUPTION_CREATED`
- **THEN** no notification is created for P for that event type

---

### Requirement: Occupancy HIGH/FULL notifications (RF-044, Could)

The system SHALL generate occupancy alert notifications when a subscribed trip's occupancy reaches HIGH or FULL.

#### Scenario: Occupancy reaches HIGH on a subscribed trip
- **WHEN** an `OccupancyChanged` event indicates occupancy HIGH for planned trip T and passenger P has an active TRIP subscription for T with `OCCUPANCY_ALERT` enabled
- **THEN** the system creates an IN_APP notification for P indicating high occupancy

---

### Requirement: Multi-channel delivery: in-app (mandatory) and simulated email (RF-045)

The system SHALL deliver notifications via the IN_APP channel (always) and via EMAIL (simulated SMTP through Mailpit) when the passenger has EMAIL in their channel preferences. The system SHALL NOT support push or SMS channels.

#### Scenario: In-app notification is always created
- **WHEN** a notification is generated for passenger P
- **THEN** an in-app notification record is persisted and retrievable via `GET /api/v1/notifications`

#### Scenario: Email notification sent when EMAIL channel is enabled
- **WHEN** a notification is generated for passenger P whose preferences include the EMAIL channel
- **THEN** the system sends an email via SMTP to the passenger's registered email address

#### Scenario: Email notification not sent when EMAIL channel is disabled
- **WHEN** a notification is generated for passenger P whose preferences do not include the EMAIL channel
- **THEN** no email is sent; only the in-app notification is created

---

### Requirement: Passenger can query received in-app notifications (RF-046)

The system SHALL allow an authenticated passenger to retrieve their in-app notifications via `GET /api/v1/notifications`, optionally filtered by read status.

#### Scenario: Passenger lists all received notifications
- **WHEN** an authenticated passenger requests `GET /api/v1/notifications`
- **THEN** the system returns HTTP 200 OK with a list of all in-app notifications for that passenger, newest first

#### Scenario: Passenger filters unread notifications
- **WHEN** an authenticated passenger requests `GET /api/v1/notifications?unread=true`
- **THEN** the system returns HTTP 200 OK with only notifications where `readAt` is null

#### Scenario: Passenger marks notification as read
- **WHEN** an authenticated passenger submits `POST /api/v1/notifications/{id}/read`
- **THEN** the system returns HTTP 200 OK with the notification's `readAt` timestamp set

#### Scenario: Passenger cannot access another passenger's notifications
- **WHEN** an authenticated passenger requests `GET /api/v1/notifications` 
- **THEN** the response contains only notifications whose `passengerId` matches the authenticated user

---

### Requirement: At-least-once delivery with deduplication, retries, and dead-letter (RF-047)

The system SHALL deliver notifications at-least-once, deduplicating on the composite key (eventId, passengerId, channel), with a maximum of 3 retry attempts before moving the delivery to a dead-letter queue (DLQ).

#### Scenario: Duplicate event does not produce duplicate notification
- **WHEN** the same domain event (same `eventId`) is consumed twice for the same passenger and channel
- **THEN** only one notification is created due to deduplication on (eventId, passengerId, channel)

#### Scenario: Failed delivery is retried up to 3 times
- **WHEN** a notification delivery fails (e.g., SMTP unavailable)
- **THEN** the system retries the delivery up to 3 times with exponential backoff before marking it as failed

#### Scenario: Permanently failed delivery goes to dead-letter queue
- **WHEN** a notification delivery fails after 3 retry attempts
- **THEN** the delivery record is moved to the `dead_letter_queue` table with the failure reason and timestamp

#### Scenario: Notification service failure does not affect other services
- **WHEN** the Notifications service is unavailable
- **THEN** Core and Ticketing services continue to operate normally; events remain in the broker until the Notifications service recovers
