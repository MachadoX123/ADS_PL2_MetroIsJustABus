# .ai/steering/product.md

## MetroIsJustABus — Product Vision

## Value Proposition

MetroIsJustABus is a distributed urban mobility platform that helps passengers understand the bus network, travel safely and efficiently, and receive timely updates when trips are disrupted. It also gives operational staff the tools to maintain the network, manage ticket types and validation rules, and handle service disruptions without forcing passengers to rely on outdated information.

## The Problem We Solve

1. Passengers need to consult the network, lines, stops, schedules and planned trips before and during travel.
2. Passengers need to be informed of known changes to normal operations, such as delays, cancellations and diversions.
3. Passengers need to buy and manage public transport tickets with clear validity rules and a straightforward account experience.
4. Staff need a reliable way to maintain route data, service calendars, ticket catalogues and disruption records.
5. The system must operate as a resilient distributed platform where failures in one component do not block unrelated passenger services.

## Solution

- Deliver a passenger-facing web application that exposes route, stop, timetable and trip information without requiring an account for basic consultation.
- Implement a distributed multi-component architecture with a Core information system, a Ticketing/Validation service, and a Notification service connected through explicit APIs and messages/events.
- Support operational management of network data, disruptions, ticket catalogues and capacity information while ensuring notification and validation logic remain consistent and reliable in the presence of failures.

## What This Product Is NOT

- It is not a single monolithic backend or a generic all-in-one transport admin system.
- It is not a real-time GPS vehicle tracking system or a live dispatch platform based on location feeds.
- It is not a real payment provider or a production-grade bank integration; the payment flow is simulated with configurable faults for testing.

## Audience

1. Passengers who want to check routes, plan journeys, buy tickets, and receive relevant updates about lines, stops and trips.
2. Operational staff who maintain the network, ticket catalogue, schedules, disruptions and capacity information.
3. System operators and developers responsible for the distributed platform, reliability, observability and deployment of the service.

## Core Features (MVP)

1. Network and timetable browsing for lines, stops and scheduled trips, including ordered stop sequences and operational variations by day or condition.
2. Disruption management for delays, cancellations, diversions and scheduled service changes, with affected passenger information updated according to the current state.
3. Passenger accounts and authentication with role-based access so staff use the same web application in a protected section while passengers access the public-facing features.
4. Ticket purchase flow with multiple ticket types (single journey, 10 journeys, daily pass and monthly pass), simulated payment and controlled validation logic.
5. Ticket validation and occupancy tracking to determine validity, record successful validations and expose capacity information to staff and, where appropriate, passengers.
6. Subscription and notification support so passengers can follow relevant lines, stops or trips and receive updates when changes affect them, using an independent notification boundary.
7. Resilient distributed integration patterns such as explicit interfaces, messaging, idempotency keys, deduplication and dead-letter handling to avoid duplicate tickets, validations or notifications.
