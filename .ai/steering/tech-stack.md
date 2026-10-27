# .ai/steering/tech-stack.md

## Tech Stack — MetroIsJustABus

### Frontend

- **Framework:** React 19 + TypeScript (Vite SPA)
- **UI:** Tailwind CSS + shadcn/ui (Radix UI primitives) + Lucide Icons
- **State & Data Fetching:** TanStack Query (React Query) v5 + Zustand

**Why:** 
- A modern TypeScript-based Single Page Application (SPA) cleanly decouples passenger and staff user interfaces from backend microservice lifecycles.
- **TanStack Query** handles client-side caching, automatic revalidation, and background updates for read-heavy transport data (lines, stops, published timetables, active disruptions).
- **Zustand** provides lightweight, unopinionated client-side state for auth session management (JWT tokens, user profile) and UI filters.
- **Tailwind CSS + shadcn/ui** enables fast, accessible, mobile-first interface development (critical for passengers on smartphones and operational staff on desktop/tablet devices, satisfying RNF-012).

---

### Backend (Dual Polyglot: C# & Java)

A distributed microservices architecture dividing system domains between **C# (.NET 8/9)** and **Java 21 (Spring Boot 3)**. This approach preserves strong typing and architectural consistency across the engineering team while demonstrating multi-ecosystem interoperability.

- **API Specification & Gateway:** Nginx Reverse Proxy / API Gateway routing `/api/v1/*`
- **Validation:** 
  - Java: Jakarta / Bean Validation (`@Valid`, `@NotNull`, DTOs)
  - C#: FluentValidation / DataAnnotations + DTOs
- **Auth:** JWT (JSON Web Tokens) with role-based claims (`passenger` vs. `staff`) + Argon2/bcrypt
- **Real-time:** Server-Sent Events (SSE) or WebSockets for live disruption alerts and occupancy updates
- **Queues & Messaging:** RabbitMQ v4 (AMQP 0-9-1) with Topic Exchanges and Dead-Letter Queues (DLQ)

---

#### 1. Core Service — Java (Spring Boot 3 & Java 21 LTS)

Responsible for master network data (lines, stops, timetables, planned trips, and daily trip occurrences), user accounts/RBAC, and trip occupancy aggregation.

- **Framework:** Spring Boot 3.3+ (Java 21 LTS)
- **ORM / Persistence:** Spring Data JPA / Hibernate with PostgreSQL
- **Messaging:** Spring AMQP (RabbitMQ)

**Why:**
- The transport network domain requires strong relational integrity and complex domain modeling (`lines -> line_stops -> stops`; `schedules -> planned_trips -> daily_trips`).
- Spring Boot provides enterprise-grade transaction management, robust JPA/Hibernate mapping, mature security filters, and proven reliability for master data.
- Implements the Transactional Outbox pattern to reliably publish schedule and trip updates to RabbitMQ without distributed two-phase commits.

---

#### 2. Ticketing & Validation Service — C# (.NET 8/9)

Responsible for ticket catalog management, purchase flows with compensatory Sagas, ticket lifecycle state machines (`BOUGHT`, `ACTIVE`, `DEPLETED`, `EXPIRED`, `CANCELLED`), and the high-throughput ticket validation engine (~20 validations/sec peak load).

- **Framework:** ASP.NET Core Web API / Minimal APIs (.NET 8/9 LTS)
- **ORM / Persistence:** Entity Framework Core (EF Core) with PostgreSQL
- **Messaging / Sagas:** MassTransit (RabbitMQ) for Saga orchestration and Outbox pattern

**Why:**
- **High Throughput & Low Latency:** .NET 8/9 is exceptionally fast and optimized for high-throughput, low-allocation operations, making it ideal for the ~20 validations/sec sub-second response requirement.
- **Fault-Tolerant Sagas:** MassTransit provides battle-tested State Machine Sagas with automatic compensation to integrate with the simulated Payment Gateway (handling injected timeouts and payment failures reliably with `Idempotency-Key` headers).
- Resilient and isolated: If other services degrade, ticket validation continues operating independently. Upon validation, it immediately emits `validation.accepted` to RabbitMQ for eventual occupancy updates in Core.

---

#### 3. Notifications Service — Java (Spring Boot 3) or C# Worker Service

Responsible for passenger subscriptions (lines, stops, planned trips), notification preferences, affected passenger determination, and multi-channel delivery (in-app feed and simulated email via Mailpit).

- **Framework:** Spring Boot 3.3+ (with Spring AMQP & Spring Mail) or C# Worker Service (.NET 8/9 with MassTransit)
- **ORM / Persistence:** Spring Data JPA or EF Core with PostgreSQL
- **Messaging:** RabbitMQ Consumer with Dead-Letter Queue (DLQ)

**Why:**
- **Decoupled Application Boundary:** Satisfies the strict assignment requirement for an independent application boundary.
- **Asynchronous Event-Driven Architecture:** Consumes disruption and schedule events from RabbitMQ without blocking timetable browsing or ticketing (RNF-004).
- Evaluates subscriber matches when disruption events arrive, enforces deduplication by `(event, passenger, channel)`, manages retry backoff, and routes dead letters to DLQs (RF-047).

---

#### 4. Disruptions Service — C# (.NET 8/9 Minimal API)

Responsible for recording, calculating impact, and managing the lifecycle of delays, cancellations, and diversions across lines, stops, trips, or operational periods.

- **Framework:** ASP.NET Core Minimal APIs (.NET 8/9)
- **ORM / Persistence:** Entity Framework Core (EF Core) with PostgreSQL
- **Messaging:** RabbitMQ Producer with Transactional Outbox

**Why:**
- Separates highly volatile, ephemeral operational changes from stable network timetables, preventing disruption updates from degrading general network lookup performance.
- Enables graceful degradation: if the disruptions service is temporarily unavailable, passengers can still view scheduled timetables with a fallback notice.
- Directly publishes domain events (`disruption.created`, `disruption.updated`, `disruption.resolved`) to RabbitMQ for consumption by Notifications.

---

### Versions (majors)

- **Frontend:** React `19.x`, TypeScript `5.x`, Vite `6.x`, Tailwind CSS `3.4+` / `4.x`
- **C# / .NET:** `.NET 8 LTS` or `.NET 9`, EF Core `8/9`, MassTransit `8.x`
- **Java:** `Java 21 LTS`, Spring Boot `3.3+`, Hibernate `6.x`
- **Database:** `PostgreSQL 16`
- **Message Broker:** `RabbitMQ 4.x` (or `3.13` Alpine)
- **Containerization:** `Docker 27.x` & `Docker Compose v2.x`

---

### Architectural Decisions

1. **Dual-Ecosystem Polyglot (C# + Java):** Balances language diversity and distributed system evaluation with engineering efficiency. Both ecosystems share strong static typing, mature dependency injection, and enterprise-grade ORMs, significantly lowering cognitive context-switching for the team.
2. **Database-per-Service (Single Postgres Instance):** Each microservice owns an isolated logical PostgreSQL database (e.g., `core_db`, `ticketing_db`, `notifications_db`, `disruptions_db`) running on a single PostgreSQL 16 container in Docker.
3. **Transactional Outbox & Idempotency:** State modifications that emit domain events write to a local `outbox` table within the same ACID transaction. Critical write endpoints enforce `Idempotency-Key` headers.
4. **Eventual Consistency for Occupancy:** Ticket validations do not perform cross-service synchronous updates; they emit `validation.accepted` to RabbitMQ, which the Core service consumes to update trip occupancy asynchronously.
5. **API Gateway (Nginx):** A unified reverse proxy serves the React frontend and routes `/api/v1/{service}` endpoints to respective microservices, eliminating cross-origin CORS hurdles and unifying SSL/authentication boundaries.
6. **Simulated External Services:**
   - **Payment Gateway Simulator:** Lightweight mock with configurable latency and error injection.
   - **Validator Simulator:** Dedicated load/event generator script for stress-testing ticket validation.
   - **Test SMTP:** Mailpit container providing an embedded web UI to inspect dispatched emails.

---

### Why PostgreSQL?

PostgreSQL provides robust relational data modeling with strict referential integrity (`lines -> line_stops -> stops`, `schedules -> planned_trips -> daily_trips`, `users -> tickets -> validations`) and database-level uniqueness constraints that prevent business rule violations. It offers world-class driver and ORM support across both backend languages (EF Core in .NET, Hibernate/JPA in Java) and strong ACID transaction guarantees required for outbox tables and ticket states.
