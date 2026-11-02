# .ai/steering/product.md

## MetroIsJustABus — Product Vision

Distributed urban mobility platform: passengers consult the bus network, travel safely, and get timely disruption updates; staff maintain network data, ticket catalogues, and disruptions — without passengers relying on outdated info.

## Problem

1. Passengers need network/lines/stops/schedules/trips before and during travel.
2. Passengers need updates on delays, cancellations, diversions.
3. Passengers need to buy and manage tickets with clear validity rules.
4. Staff need reliable tools to maintain routes, calendars, ticket catalogues, disruptions.
5. The system must be a resilient distributed platform — one component's failure must not block unrelated services.

## Solution

- Passenger web app: route/stop/timetable/trip info without requiring an account.
- Distributed multi-component architecture: Core information system + Ticketing/Validation + Notifications, connected via explicit APIs and events.
- Staff operations for network data, disruptions, ticket catalogues, capacity — with consistent notification/validation under failures.

## NOT

- Not a monolithic backend or all-in-one admin system.
- Not a real-time GPS tracking / live dispatch platform.
- Not a real payment provider — payment is simulated with configurable faults.

## Audience

1. **Passengers** — check routes, plan journeys, buy tickets, receive updates.
2. **Operational staff** — maintain network, ticket catalogue, schedules, disruptions, capacity.
3. **Operators/developers** — reliability, observability, deployment.

## Core Features (MVP)

1. Network & timetable browsing (lines, stops, ordered stop sequences, operational variations by day/condition).
2. Disruption management (delays, cancellations, diversions, service changes) reflected in passenger info.
3. Accounts & auth with RBAC — staff use a protected section of the same web app.
4. Ticket purchase: single journey, 10-journey, daily pass, monthly pass; simulated payment; controlled validation.
5. Ticket validation & occupancy tracking — validity determination, accepted validations, capacity exposure.
6. Subscriptions & notifications — follow lines/stops/trips, receive updates via an independent notification boundary.
7. Resilient integration patterns — explicit interfaces, messaging, idempotency keys, deduplication, DLQ (no duplicate tickets/validations/notifications).
