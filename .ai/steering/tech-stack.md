# .ai/steering/tech-stack.md

## Tech Stack — MetroIsJustABus

### Frontend

- **Framework:** React 19 + TypeScript (Vite SPA)
- **UI:** Tailwind CSS + shadcn/ui (Radix) + Lucide Icons
- **State/Data:** TanStack Query v5 (caching, revalidation, background updates for read-heavy transport data) + Zustand (auth session/JWT, UI filters)
- Tailwind + shadcn/ui → fast, accessible, mobile-first UI (passengers on smartphones, staff on desktop/tablet — RNF-012). SPA decouples passenger/staff UIs from backend microservice lifecycles.

---

### Backend — Dual Polyglot (C# .NET 8/9 + Java 21 Spring Boot 3)

Distributed microservices split across both ecosystems (strong typing, mature DI, enterprise ORMs in both → low context-switching).

- **Gateway:** Nginx reverse proxy routing `/api/v1/*`
- **Validation:** Java: Jakarta/Bean Validation (`@Valid`, DTOs) · C#: FluentValidation/DataAnnotations + DTOs
- **Auth:** JWT with role claims (`passenger`/`staff`) + Argon2/bcrypt
- **Real-time:** SSE or WebSockets (live disruption alerts, occupancy updates)
- **Messaging:** RabbitMQ v4 (AMQP 0-9-1), topic exchanges + DLQ

#### 1. Core Service — Java (Spring Boot 3.3+, Java 21 LTS)

Master network data (`lines → line_stops → stops`; `schedules → planned_trips → daily_trips`), user accounts/RBAC, trip occupancy aggregation.

- Spring Data JPA/Hibernate + PostgreSQL · Spring AMQP (RabbitMQ)
- Strong relational integrity, enterprise transaction management, mature security filters → ideal for master data.
- Transactional Outbox publishes schedule/trip updates to RabbitMQ without 2PC.

#### 2. Ticketing & Validation — C# (.NET 8/9)

Ticket catalogue, purchase flows with compensatory Sagas, ticket state machine (`BOUGHT`, `ACTIVE`, `DEPLETED`, `EXPIRED`, `CANCELLED`), high-throughput validation engine (~20 validations/sec peak, sub-second).

- ASP.NET Core Minimal APIs · EF Core + PostgreSQL · MassTransit (RabbitMQ) for Sagas + Outbox
- .NET 8/9 optimized for high-throughput, low-allocation ops → meets ~20 val/sec requirement.
- MassTransit State Machine Sagas with automatic compensation integrate with the simulated Payment Gateway (injected timeouts/failures handled via `Idempotency-Key`).
- Isolated: validation keeps working if other services degrade. Emits `validation.accepted` to RabbitMQ → eventual occupancy update in Core.

#### 3. Notifications Service — Java (Spring Boot 3) or C# Worker

Passenger subscriptions (lines/stops/planned trips), preferences, affected-passenger determination, multi-channel delivery (in-app feed + simulated email via Mailpit).

- Spring Boot 3.3+ (Spring AMQP + Spring Mail) or C# Worker (.NET 8/9 + MassTransit) · JPA or EF Core + PostgreSQL · RabbitMQ consumer with DLQ
- Independent application boundary (assignment requirement). Consumes disruption/schedule events async — never blocks timetable browsing or ticketing (RNF-004).
- Dedup by `(event, passenger, channel)`, retry backoff, dead letters → DLQ (RF-047).

#### 4. Disruptions Service — C# (.NET 8/9 Minimal API)

Record, calculate impact, manage lifecycle of delays/cancellations/diversions across lines, stops, trips, or operational periods.

- ASP.NET Core Minimal APIs · EF Core + PostgreSQL · RabbitMQ producer with Transactional Outbox
- Separates volatile ephemeral changes from stable timetables → disruption updates don't degrade network lookups. Graceful degradation: if down, passengers still see scheduled timetables with a fallback notice.
- Publishes `disruption.created` / `disruption.updated` / `disruption.resolved` → consumed by Notifications.

---

### Versions

| Layer | Version |
|---|---|
| Frontend | React `19.x`, TS `5.x`, Vite `6.x`, Tailwind `3.4+`/`4.x` |
| C#/.NET | `.NET 8 LTS` or `9`, EF Core `8/9`, MassTransit `8.x` |
| Java | Java `21 LTS`, Spring Boot `3.3+`, Hibernate `6.x` |
| Database | PostgreSQL `16` |
| Broker | RabbitMQ `4.x` (or `3.13` Alpine) |
| Containers | Docker `27.x`, Compose `v2.x` |

---

### Architectural Decisions

1. **Polyglot (C# + Java):** language diversity + distributed-system evaluation with engineering efficiency; both have strong static typing, mature DI, enterprise ORMs.
2. **Database-per-Service on one Postgres 16 container:** isolated logical DBs — `core_db`, `ticketing_db`, `notifications_db`, `disruptions_db`.
3. **Transactional Outbox + Idempotency:** event-emitting writes go to a local `outbox` table in the same ACID transaction; critical write endpoints enforce `Idempotency-Key` headers.
4. **Eventual consistency for occupancy:** validations emit `validation.accepted` to RabbitMQ; Core consumes async — no cross-service sync updates.
5. **API Gateway (Nginx):** unified reverse proxy serves the React frontend and routes `/api/v1/{service}` → respective microservices; eliminates CORS, unifies SSL/auth boundary.
6. **Simulated external services:** Payment Gateway Simulator (configurable latency + error injection) · Validator Simulator (load/event generator for validation stress-testing) · Mailpit (test SMTP with web UI to inspect emails).

### Why PostgreSQL?

Strict referential integrity (`lines → line_stops → stops`, `schedules → planned_trips → daily_trips`, `users → tickets → validations`), DB-level uniqueness constraints preventing business-rule violations, world-class drivers/ORMs in both languages (EF Core, Hibernate/JPA), strong ACID guarantees for outbox tables and ticket states.
