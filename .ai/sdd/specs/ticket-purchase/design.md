# Technical Design: Ticket Purchase & Issuance

**Feature Name:** Ticket Purchase & Issuance  
**Directory:** `.ai/sdd/specs/ticket-purchase/design.md`  
**Branch:** `4-feat-ticket-purchase`  
**SDLC Phase:** PL6 — Part 3: Preliminary Design  
**Status:** Initial Design (Draft for Team Review)  
**Specification baseline:** [`requirements.md`](requirements.md), `REQ-TKP-01`–`REQ-TKP-12`, Acceptance Scenarios 1–11  

**Source hierarchy:** The official *Automated Software Engineering Course Project 2026/2027* statement is authoritative (Technical Description and Communication/Integration, pp. 7–9). `REQ/REQUISITOS.md` is the team's refinement (`RF-018`–`RF-026`, relevant RNF and AS entries). `.ai/steering/{product,tech-stack,conventions,principles}.md` records adopted project conventions. **Proposed implementation details in this document are not new official requirements or approved team decisions.**

**Feature boundary:** Authenticated passenger selects a configured ticket type, makes a **simulated** payment, receives a ticket if the purchase succeeds, and consults their own tickets. Ticket validation, journey consumption, staff catalogue administration, trip occupancy, and notifications belong to other features. The initial PL7 vertical slice is **Scenario 1**, subject to confirmation of the one-ticket-per-request proposal (`DEC-TKP-01`) and the simulator/authentication interfaces.

---

## 1. Main Components & Responsibilities

```mermaid
flowchart TD
    P["Authenticated passenger"] --> SPA["React 19 / TypeScript SPA<br/>Ticket catalogue, checkout, My Tickets"]
    SPA -->|"HTTP dev (HTTPS prod planned) + Bearer JWT + Idempotency-Key"| GW["Nginx API Gateway"]
    GW -->|"/api/v1/ticketing/*"| CTRL["Ticketing Controllers<br/>Java 21 / Spring Boot 3"]
    CTRL --> SVC["Purchase / Catalogue / Ticket Query Services"]
    SVC --> REPO["Spring Data JPA Repositories"]
    REPO --> DB[("PostgreSQL 16<br/>ticketing_db")]
    SVC -->|"Approved / rejected / uncertain outcome; transport TBD"| SIM["PaymentGateway port + simulated adapter<br/>in-process or separate; not implemented"]
    CORE["Core: JWT issuer / user authority"] -.->|"Signed JWT: sub + role; Ticketing validates independently"| CTRL
    SVC -.->|"Only if event required: Transactional Outbox"| OUT[("Local outbox")]
    OUT -.->|"Future publisher"| MQ["RabbitMQ"]
```

| Component | Responsibility | Boundary / status |
|---|---|---|
| **React SPA** | Show available ticket types/prices; submit a purchase; display payment/purchase status and the passenger's tickets. Use TanStack Query for server state and existing Zustand auth state. | Shared passenger web app; not a new separately deployed UI. **To implement.** |
| **Nginx** | Route `/api/v1/ticketing/` to the Ticketing backend; propagate correlation identifiers and standard request headers. | This prefix exists in the examined repository (`listen 80` / HTTP in dev); HTTPS/TLS is a **production goal, not currently implemented**. The generic `/api/v1/{resource}` text in `conventions.md` needs a team-level clarification for service-prefixed routes. |
| **Core Service** | Own users, roles and JWT issuance. | Core is **not** queried via `core_db` from Ticketing. `JwtTokenProvider.java` emits `sub` = user UUID, `role` claim and `exp` (24 h by default); Compose supplies the same `JWT_SECRET` variable to both backends. `signWith(signingKey)` does **not** fix HS256 despite the source comment: verify/agree allowed HMAC algorithms. Ticketing-side verification is **not yet implemented**. |
| **Ticketing Controller + DTOs** | Validate request body and headers, authenticate/authorize passenger, return the standard JSON error contract, avoid exposing persistence entities. | Java records + Jakarta Validation, `@RestControllerAdvice`; **to implement**. |
| **Ticketing purchase orchestration** | Ensure idempotency, call the configured simulated payment boundary, issue a ticket only on confirmed success, track pending/failure/recovery outcomes. | Purchase service, local transactions, Saga/reconciliation; **to implement**. |
| **Catalogue/ticket query services** | Read configured types and list only tickets belonging to the authenticated passenger. | Staff catalogue modifications are another feature. |
| **PostgreSQL `ticketing_db`** | Persist catalogue, purchases, issued tickets and recovery metadata. | Own logical DB in the existing shared PostgreSQL Docker container; Flyway-managed schema. |
| **Simulated Payment Gateway** | Return configurable approved/rejected/timeout outcomes and expose enough operation identity for safe retry/reconciliation. | Required by `RF-021`/`AS-05`, but **no implementation was found in the updated ZIP**. It can be an in-process adapter behind a `PaymentGateway` Java port or a separate simulator if the team chooses; **no pre-existing HTTP contract is assumed**. |
| **RabbitMQ / Outbox** | Publish reliable domain events **if** another component has a documented need to consume purchase events. | Team's cross-service pattern is outbox + RabbitMQ, but **no new `purchase.*` event is justified merely by this feature**. This is a conditional integration point, not a new required component. |

**Current codebase check:** In the examined repository ZIP, `DEV/services/ticketing/` contains the Spring Boot skeleton, Dockerfile and health endpoint, but not the purchase entities, migrations, payment adapter or API. All paths and classes below are design targets, not already implemented files.

---

## 2. Relevant Domain Entities & Data Structures

### 2.1 Database schema — PostgreSQL `ticketing_db` (preliminary)

Conventions: **plural `snake_case`** table names, `snake_case` columns, `id UUID`, `created_at`, `updated_at` on every table. Persist foreign keys **within** `ticketing_db`; store `passenger_id` as a UUID reference to Core's authoritative identity **without cross-database foreign keys**. Flyway creates and evolves the schema. Never edit a migration already applied to a shared environment.

| Table | Essential fields (proposed) | Constraints / purpose |
|---|---|---|
| **`ticket_types`** | `id`, `code`, `name`, `price_amount`, `currency_code`, `journey_limit` (nullable for time passes), `validity_policy`, `is_available`, timestamps | Four team-defined types. Catalogue is **read-only in this feature**; later staff-management functionality owns changes. `code` unique. Price and validity representation require catalogue contract agreement. |
| **`purchases`** | `id`, `passenger_id`, `ticket_type_id`, `idempotency_key`, `request_fingerprint`, `amount_snapshot`, `currency_snapshot`, `status`, `payment_operation_id`, `payment_reference`, `last_error_code`, timestamps | One **proposed** ticket per purchase. `UNIQUE(passenger_id, idempotency_key)` guards concurrent duplicate submissions; the request fingerprint detects reuse for a different payload. Internal status tracks payment/recovery, distinct from ticket state. |
| **`tickets`** | `id`, `purchase_id`, `ticket_type_id`, `passenger_id`, `state`, `remaining_journeys`, `first_validated_at` (nullable), `expires_at` (nullable), timestamps | `purchase_id UNIQUE` enforces at most one issued ticket per purchase **if `DEC-TKP-01` is accepted**. State is one of the five team-defined ticket states. Validity start stays `NULL` on purchase for passes. |

**Preliminary relational sketch (not an executable migration):**

```text
 ticket_types (id PK, code UQ, ...)
        | 1
        | ----< purchases (id PK, passenger_id UUID, ticket_type_id FK,
        |                 idempotency_key, status, payment_operation_id, ...)
        |                    | 1
        |                    | ----- 0..1 tickets (id PK, purchase_id FK+UQ,
        |                              passenger_id UUID, ticket_type_id FK, state, ...)
        | 1
        | -------------------------^ (ticket_type_id FK)

 Core users are referenced by UUID only; no SQL join/FK to core_db.users.
```

**Catalogue bootstrap/test fixtures:** The updated repository has **no Ticketing migrations or seed data**. Provide deterministic, test-only fixtures for the four team-defined types; agree how the development environment is populated without assigning invented fare prices to production. Staff catalogue administration remains a separate feature.

**Illustrative Flyway DDL fragments** (subject to team review before creating `V1__...sql`):

```sql
-- Shared table convention; details remain design proposals, not migration code.
-- The real migration must also include all agreed FK/NOT NULL/CHECK constraints.
CREATE TABLE purchases (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    passenger_id UUID NOT NULL,
    ticket_type_id UUID NOT NULL REFERENCES ticket_types(id),
    idempotency_key VARCHAR(255) NOT NULL,
    request_fingerprint VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL,
    amount_snapshot NUMERIC(10,2) NOT NULL,
    currency_snapshot CHAR(3) NOT NULL,
    payment_operation_id UUID NOT NULL UNIQUE,
    payment_reference VARCHAR(255),
    last_error_code VARCHAR(80),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_purchases_passenger_key UNIQUE (passenger_id, idempotency_key)
);

-- Applied only if DEC-TKP-01 is accepted:
-- UNIQUE (purchase_id) on tickets prevents two issued tickets for one purchase.
```

**Required consistency points:**

- **Single local transaction for successful finalization:** update purchase to a confirmed/completed state **and** insert the ticket atomically in `ticketing_db` (`@Transactional`). There must be no completed purchase without its ticket in the local database.
- **Do not hold a database transaction or row lock open while calling the external simulator.** Persist a pending operation, call the gateway, and finalize in a separate transaction. Use a bounded claim/lease or equivalent ownership mechanism to prevent concurrent workers independently invoking payment for the same operation; the exact mechanism is a design decision.
- **Provider operation identity:** use a stable `payment_operation_id` (or provider-supported equivalent) across retries. If the simulator cannot query or deduplicate by operation ID, safe recovery of uncertain outcomes is **blocked** until the team defines an equivalent contract.
- **Price preservation:** the purchase records a price/currency snapshot, so a future catalogue edit does not change historical amounts. This is a **proposed data-integrity design**, not an invoicing requirement.
- **Ticket validity:** single/10-journey limits and monthly semantics must come from the agreed catalogue/validation policy; **do not invent fixed expiry periods**. For time passes, `first_validated_at = NULL` at issuance and validity does **not** start at purchase. Validation later owns consumption/activation.
- **Additional tables:** a dedicated `payment_attempts` or `purchase_recovery_tasks` table may be justified when recovery needs multiple attempts/history, but it is **not assumed mandatory** for the initial slice. An `outbox_events` table is needed **only** when a documented cross-service event must be published.

### 2.2 Java / Spring Boot model (proposed locations)

Organize by feature, using constructor injection and DTO records. Examples of target packages under `DEV/services/ticketing/src/main/java/com/metroisjustabus/ticketing/`:

```text
purchase/
  api/PurchaseController.java
  api/dto/CreatePurchaseRequest.java
  api/dto/PurchaseResponse.java
  application/PurchaseService.java
  domain/PurchaseStatus.java
  persistence/PurchaseEntity.java
  persistence/PurchaseRepository.java
  payment/PaymentGateway.java          # contract/port, no real provider
  payment/SimulatedPaymentAdapter.java # planned; in-process or remote adapter by team decision
catalogue/
  api/TicketTypeController.java
  persistence/TicketTypeEntity.java
  persistence/TicketTypeRepository.java
ticket/
  api/TicketController.java
  persistence/TicketEntity.java
  persistence/TicketRepository.java
security/  # JWT verification / authenticated-passenger extraction
```

**Domain distinction:** `PurchaseStatus` represents the **payment/purchase operation** (internal proposed states such as `PENDING_PAYMENT`, `PAYMENT_CONFIRMED`, `COMPLETED`, `REJECTED`, `RECOVERY_REQUIRED`, `COMPENSATED`). `TicketState` represents the **five ticket states from `RF-025`/`AS-08`**: `COMPRADO`, `ATIVO`, `ESGOTADO`, `EXPIRADO`, `CANCELADO`; `tech-stack.md` names the corresponding states `BOUGHT`, `ACTIVE`, `DEPLETED`, `EXPIRED`, `CANCELLED`. **These are alternative labels, not additional states.** Keep the RF-025 values in this draft pending agreement on one canonical DB/API encoding or a documented Java mapping. Purchase statuses and ticket states are **not interchangeable**. Internal purchase statuses are an unapproved proposal; finalize transitions in review before implementation.

### 2.3 Data Transfer Objects (provisional contracts)

```java
// Conceptual DTOs: names and fields require confirmation; not existing code.
public record CreatePurchaseRequest(UUID ticketTypeId) {}

public record PurchaseResponse(
    UUID purchaseId,
    String purchaseStatus,
    UUID ticketId,           // null while pending / on a failure
    String ticketState,      // null before issuance
    String amount,           // decimal string or numeric contract: decide
    String currency
) {}

public record TicketSummaryResponse(
    UUID ticketId,
    UUID ticketTypeId,
    String ticketTypeName,
    String state,
    Integer remainingJourneys,
    java.time.Instant firstValidatedAt,
    java.time.Instant expiresAt
) {}
```

DTOs never accept `passengerId` as an ownership field in the purchase request. The backend derives it from a **verified** JWT/security principal. Implement Bean Validation for required fields and Zod validation of API payloads in React per `conventions.md`.

---

## 3. Interfaces & Component Interactions

**All endpoint paths and response details below are proposals (`DEC-TKP-03`, `DEC-TKP-04`) based on the existing Nginx `/api/v1/ticketing/` route.** They are not exact interfaces specified by the course statement and must be confirmed by the group before implementation.

### Route: `GET /api/v1/ticketing/ticket-types` — catalogue read

- **Purpose:** Provide the four staff-configured ticket categories and their current prices/conditions (`REQ-TKP-01`, Scenario 8).
- **Request:** No body. Whether catalogue browsing is public or authenticated is a team decision; **purchase and personal ticket browsing require authentication regardless**.
- **Proposed response `200 OK`:**

```json
[
  {
    "id": "b24712cf-fc1c-4c55-94ae-ea1732f818a1",
    "code": "DAILY_24H",
    "name": "Daily pass (24 hours)",
    "price": "4.00",
    "currency": "EUR",
    "validityStartsAt": "FIRST_ACCEPTED_VALIDATION"
  }
]
```

The amount/currency here are **illustrative test data**, not a mandated ticket price or currency. All four team-defined types must be represented by the catalogue in Scenario 8.

### Route: `POST /api/v1/ticketing/purchases` — purchase request

- **Headers:** `Authorization: Bearer <JWT>`, `Idempotency-Key: <opaque-key>`, optional `X-Correlation-ID`, `Content-Type: application/json`.
- **Identity:** The existing Core `JwtTokenProvider.java` signs JWTs with `sub` as user UUID, `role` as a string and standard expiry (default 24 h). Compose already supplies `JWT_SECRET` to both Core and Ticketing. Ticketing must **implement** signature, expiry, allowed HMAC algorithm and `passenger` role verification **server-side** before deriving the passenger ID. Because Core uses `signWith(signingKey)` without specifying an algorithm, do **not** hard-code an HS256 assumption; verify compatibility with actual Core-issued test tokens. Neither key sharing nor issuance proves Ticketing validation is already implemented.
- **Proposed request:**

```json
{ "ticketTypeId": "b24712cf-fc1c-4c55-94ae-ea1732f818a1" }
```

- **Proposed successful response (`201 Created`, Scenario 1):**

```json
{
  "purchaseId": "a75fb3b0-e499-4b10-9e9f-88832a71b442",
  "purchaseStatus": "COMPLETED",
  "ticketId": "355979c3-fbdc-4ea1-86ce-7369533496be",
  "ticketState": "COMPRADO",
  "amount": "4.00",
  "currency": "EUR"
}
```

The `COMPRADO` initial state is **proposed `DEC-TKP-02`**. No validation or pass activation occurs as part of purchase.

- **Possible responses requiring contract approval:**
  - `401` unauthenticated; `403` authenticated without passenger role; no payment call in either case (Scenario 2).
  - `400` malformed request/missing header; `404` nonexistent ticket type; `422` valid request blocked by business rule or definitively rejected payment. All errors use `{ "error": { "code": "...", "message": "..." } }`.
  - `409` **proposed** when an existing `Idempotency-Key` is reused with a *different* request fingerprint; no second payment or ticket.
  - **Same key + same payload:** return the original operation/result without repeating the payment or issuance. A completed replay might return `200 OK` with the original IDs; confirm before treating status/body as a contract (`DEC-TKP-04`).
  - **Unknown gateway result / recovery in progress:** do **not** report success or definitive rejection. A proposed `202 Accepted` with an operation status allows controlled retry/polling; exact status and response need approval.

### Route: `GET /api/v1/ticketing/tickets` — my tickets

- **Headers:** Valid passenger JWT; no `passengerId` supplied by the client.
- **Query:** `WHERE passenger_id = :authenticatedPassengerId` in Ticketing's own DB (`REQ-TKP-08`, Scenario 6).
- **Proposed response `200 OK`:** a list of `TicketSummaryResponse` objects containing type, state, remaining journeys when relevant, and available validity information. For a not-yet-activated pass, `firstValidatedAt` and `expiresAt` may be `null` rather than inventing a start date.
- **Authorization:** A passenger must not retrieve another passenger's tickets by changing request parameters, path variables, or client-side state.

### Simulated payment boundary: `PaymentGateway` port — implementation choice pending

The application-facing boundary should be explicit, e.g. a call with **stable purchase/payment operation ID, amount, currency, and correlation ID**, yielding a documented distinction between:

1. **Approved** — confirmed simulated payment, proceed to issue.
2. **Rejected** — definitive refusal, do not issue.
3. **Unknown/timeout** — outcome cannot be inferred from the transport error; query/reconcile before retrying any financial effect.

A **compensation/reversal** or equivalent deterministic reconciliation facility is needed to meet `RF-023` when payment was approved but issuance fails. **Do not assume these simulator capabilities already exist.** No payment simulator implementation or HTTP endpoint was found in the updated ZIP. The team may implement an **in-process simulator behind this Java port**, or choose a separate service if justified; the assignment does not require a remote HTTP hop. Unit tests may replace this boundary with a controlled test double, but PL7 integration evidence must exercise the **configured simulated implementation** or document the blocker honestly.

### Inter-service and asynchronous interfaces

- **Core:** Authenticated user identity originates in Core; prefer verification of signed JWT locally in Ticketing if approved, avoiding a synchronous Core call on every purchase. If the team requires an additional Core lookup, document its timeout/failure behavior and do not use Core tables directly.
- **Notifications:** Not part of the synchronous purchase path; Notifications downtime must not block purchase (`REQ-TKP-12`).
- **RabbitMQ / Outbox:** Do not invent an event solely for this feature. If a consumer and event contract are later agreed, append an outbox record in the **same local transaction** as the state change, publish asynchronously, and ensure consumer deduplication.

---

## 4. Sequence Diagram

**Scenario 1: successful simulated payment, issuance and persistence** — proposed flow; the diagram deliberately labels uncertain integration points.

```mermaid
sequenceDiagram
    autonumber
    actor Passenger
    participant SPA as React SPA
    participant GW as Nginx
    participant API as Ticketing API
    participant SVC as Purchase Service
    participant DB as ticketing_db
    participant PAY as Payment Simulator (contract TBD)

    Passenger->>SPA: Select one ticket type and confirm purchase
    SPA->>GW: POST /api/v1/ticketing/purchases<br/>JWT + Idempotency-Key + ticketTypeId
    GW->>API: Forward request
    API->>API: Verify JWT signature, expiry, passenger role
    alt Unauthenticated or unauthorized
        API-->>SPA: 401 / 403#59; no payment attempted
    else Authenticated passenger
        API->>SVC: purchase(passengerId, ticketTypeId, key)
        SVC->>DB: Create/claim pending purchase<br/>UNIQUE(passenger_id, idempotency_key)
        alt Existing operation for same key
            DB-->>SVC: Existing outcome / fingerprint
            SVC-->>API: Original result or pending status<br/>(no second payment)
        else New operation
            SVC->>PAY: Simulated payment(stable operation ID, amount)
            alt Payment confirmed
                PAY-->>SVC: Approved + reference
                SVC->>DB: In ONE local transaction:<br/>mark purchase completed + insert one ticket
                DB-->>SVC: Commit succeeded
                SVC-->>API: Purchase result + ticket ID
                API-->>GW: Proposed 201 Created
                GW-->>SPA: Purchase completed
                SPA-->>Passenger: Show issued ticket
            else Payment definitively rejected
                PAY-->>SVC: Rejected
                SVC->>DB: Persist rejected operation#59; no ticket
                API-->>SPA: Documented non-success error
            else Payment timed out / ambiguous
                PAY--xSVC: No definitive outcome
                SVC->>DB: Persist unknown/pending status<br/>for safe reconciliation
                API-->>SPA: Pending / recoverable result#59; never success
            end
        end
    end
```

**Failure after confirmed payment:** If ticket insertion/finalization cannot commit, the purchase is **not** treated as completed. A recovery process uses the stable payment operation reference to reverse the confirmed simulated payment **if supported**, or to retry finalization/reconcile until a consistent terminal outcome is achieved. Record attempts and avoid duplicate issuance; do **not** assert that compensation succeeds synchronously or that a reversal endpoint already exists. This additional recovery flow implements `REQ-TKP-07` / Scenario 5 and requires the team to approve the simulator/recovery contract.

---

## 5. Important Design Decisions, Alternatives & Assumptions

| Decision / alternative | Proposed or existing option | Justification / approval status |
|---|---|---|
| **Service boundary** | **Existing:** Ticketing owns purchase records and `ticketing_db`; Core remains user authority. | Adopted in `AS-01` / `tech-stack.md`. No shared application tables or direct cross-DB joins. |
| **Stack and schema management** | **Existing:** Java 21, Spring Boot 3, PostgreSQL 16, Flyway, React SPA. | Adopted in project steering; no alternative stack introduced. |
| **Purchase cardinality (`DEC-TKP-01`)** | **Proposed:** one purchase request issues one ticket. | Keeps PL7 slice bounded. **Requires team approval**; affects API and `tickets.purchase_id UNIQUE`. |
| **Initial ticket state (`DEC-TKP-02`)** | **Proposed:** issue unvalidated tickets as `COMPRADO`. | Matches team state vocabulary without activating a pass at purchase. **Requires team approval**. |
| **API namespace (`DEC-TKP-03`)** | **Proposed:** `/api/v1/ticketing/ticket-types`, `/purchases`, `/tickets`. | Matches existing Nginx routing and plural resource convention. **Requires team approval of endpoints/DTOs**. |
| **Idempotency response (`DEC-TKP-04`)** | **Proposed:** replay original outcome on same key+payload; reject changed payload, and do not repeat payment. | Strongly enforces RF-022, RNF-007. Final HTTP status, retention and key scope **remain open**. |
| **Uniqueness and concurrency** | **Proposed:** `UNIQUE(passenger_id,idempotency_key)`; fingerprint payload; stable payment operation ID; atomic finalization. | Guarantees uniqueness at DB boundary, not just a frontend check. Avoid holding DB locks across network calls. |
| **Price/history** | **Proposed:** snapshot price and currency in each purchase. | Preserves historical purchase semantics after staff catalogue changes; not a billing requirement. |
| **Payment boundary** | **Existing requirement; implementation absent:** simulator with configurable failure; propose a `PaymentGateway` Java port and a team-selected in-process adapter unless a separate component is justified. | Confirm approve/reject/timeout, stable operation identity and compensation/reconciliation capabilities before integrated failure claims. No external HTTP service is prescribed; no real provider. |
| **Saga / recovery** | **Existing team requirement; proposed mechanics:** persist pending operation, handle confirmed/unknown outcomes, recover or compensate. | Replaces 2PC; details are contingent on payment simulator support. |
| **Events and outbox** | **Conditional:** outbox only for a documented producer/consumer event contract. | Team mandates outbox for cross-service events but this feature does not establish a consumer. Avoid overengineering. |
| **Ticket validity** | **Existing:** pass validity begins on first accepted validation; purchase cannot activate it. | Exact single/10-journey expiry and monthly-period semantics belong to catalogue/validation decisions. |

**Decision boundary for PL7 Scenario 1:** The team should approve purchase cardinality, initial ticket state and the chosen simulated payment boundary. Core JWT `sub`/`role` claims and Compose `JWT_SECRET` wiring are **observed code facts**, not open identity-schema questions; implementing/verifying the Ticketing validator and agreed allowed algorithm remains outstanding. Reconcile `RF-025` vs. `tech-stack.md` state labels before freezing the enum/API. Other choices (event contracts, retention, catalogue administration, month interpretation) can remain deferred until their scenarios are implemented.

---

## 6. Failure Handling, Security & Consistency Considerations

### 6.1 Security and account isolation (`REQ-TKP-02`, `REQ-TKP-08`)

- Validate JWT signature, approved HMAC algorithm/key, expiry, and `passenger` role in Ticketing, rather than merely decoding untrusted claims. Core uses JJWT `signWith(signingKey)` (algorithm not fixed in its code); use actual Core-signed tokens for compatibility tests, not an HS256-only assumption. Reject malformed/expired tokens with `401`; missing required role with `403`.
- Obtain passenger UUID from the verified JWT `sub`. Never accept `passengerId` in a purchase request as proof of ownership; scope ticket queries at repository level.
- Configure secrets via environment variables / CI secrets, never hard-code them or print JWT/payment-sensitive data in logs. Inherit the correlation-ID and structured JSON logging convention.
- Explicitly test access by passenger A to passenger B's ticket data (Scenario 6) and staff/non-passenger attempts (authorization cases).

### 6.2 Payment outcomes and Saga recovery (`REQ-TKP-03`, `REQ-TKP-06`, `REQ-TKP-07`)

| Failure | Required invariant | Proposed recovery / test |
|---|---|---|
| Definite payment rejection | No usable ticket; purchase not reported as complete. | Persist rejected outcome; return documented non-success response; test Scenario 3. |
| Timeout / lost response | Cannot infer whether payment occurred. No duplicate gateway payment or ticket on retry. | Keep operation pending/unknown, query by stable operation reference, retry only if safe; test ambiguous-outcome behavior. |
| Payment approved, issuance transaction fails | Never leave a **permanently** paid-without-ticket outcome. | Reconcile/finalize or compensate using agreed simulator facility; track the unsettled operation and test Scenario 5. |
| Concurrent same-key requests | At most one payment effect and one issued ticket. | DB uniqueness + locked/claimed processing + stable operation ID. Test parallel requests, not only sequential repeats. |
| Client receives no final response | Retry must resolve original operation without issuing again. | Request fingerprint + original outcome lookup; test Scenario 4. |
| PostgreSQL unavailable | No false success and no ticket outside a durable transaction. | Fail safely; do not invoke payment until a durable purchase operation can be recorded. |
| Notifications unavailable | Purchase remains available when other dependencies are healthy. | No synchronous dependency; system test for failure isolation. |

**Saga caveat:** `AS-23` excludes passenger-requested refunds from the MVP. A technical **compensation of a simulated payment for failed issuance** is different from offering a user refund workflow and is still required by `RF-023`. The team must define what the simulator can actually reverse/reconcile; this design does not assert such an API currently exists.

### 6.3 Database integrity and temporal rules (`REQ-TKP-04`, `REQ-TKP-09`–`REQ-TKP-11`)

- PostgreSQL is the source of truth for persisted purchases and tickets, with local ACID transactions and uniqueness constraints. Maintain `created_at`/`updated_at` correctly through code/database defaults.
- A successful purchase has exactly one ticket only **if the one-ticket-per-request design is approved**. Never conflate a `PENDING_PAYMENT` purchase with an issued/usable ticket.
- Tickets record owner UUID and state; types/validity metadata do not depend on the current mutable catalogue price. Do not start a time pass at purchase.
- Do not claim cross-service atomicity via PostgreSQL because Core and Ticketing have separate logical databases. Use contracts, stable identifiers and eventual/compensating mechanisms where needed.

### 6.4 Verification strategy and traceability (PL7 planning only)

No tests are claimed to have been executed by this design document. The PL7 implementation must derive **real** executable tests from the eleven acceptance scenarios, with the exact commands and outcomes recorded in `validation.md`.

| Scenario | Requirements | Proposed verification |
|---|---|---|
| **1 — Successful purchase (minimum PL7 target)** | TKP-02/03/04/09/11 | Controller/service integration with PostgreSQL persistence and simulator boundary; verify one purchase + one ticket + owner and retrieval. |
| **2 — Unauthenticated** | TKP-02 | MockMvc security test; confirm zero payment calls and DB mutations. |
| **3 — Rejected payment** | TKP-03/06 | Controlled simulator refusal; verify non-success and zero tickets. |
| **4 — Retried purchase** | TKP-05 | Same key and concurrent duplicate requests; verify at most one ticket and gateway operation. |
| **5 — Compensation/recovery** | TKP-07/12 | Inject issuance failure after approval; confirm eventual reconciliation/compensation with real simulator capability where available. |
| **6 — Own tickets only** | TKP-08 | PostgreSQL integration query scoped by authenticated principal; no cross-user leakage. |
| **7 — Pass not activated by purchase** | TKP-09/10 | Persistence assertion that first validation timestamp is NULL and pass period has not started. |
| **8 — Four catalogue types** | TKP-01 | Catalogue/API test asserting configured types, prices and read-only behavior. |
| **9 — Notifications unavailable** | TKP-12 | Integrated purchase succeeds with Notifications stopped; confirm no synchronous notification dependency. |
| **10 — Payment timeout / unknown outcome** | TKP-03/05/12 | Inject ambiguous simulator outcome; verify no false success/usable ticket and one recoverable operation under retry. |
| **11 — Purchase survives restart** | TKP-11 | Restart Ticketing while preserving PostgreSQL volume; query original issued ticket and verify no extra payment/issuance. |

**PL7 constraints:** JUnit 5, MockMvc, PostgreSQL/Testcontainers for integration, React Vitest/Testing Library and Playwright as appropriate. Test identifiers must follow `Method_Scenario_ExpectedResult`; **do not invent final test method names in PL6**. Once tests are derived in PL7, synchronize their names across test code, `tasks.md`, and `validation.md` (no spec drift). Keep missing simulator or authentication integration tests marked **blocked/not run**, not passed.

### 6.5 Review checklist before using this as the PL7 baseline

1. Confirm `DEC-TKP-01` (one ticket/request), `DEC-TKP-02` (new ticket `COMPRADO`) and the canonical persisted/API state naming (`RF-025` Portuguese versus `tech-stack.md` English).
2. Confirm `DEC-TKP-03`/`DEC-TKP-04`: resource paths, retry response, key scope/retention, pending outcome representation.
3. Reuse the verified facts from Core JWT issuer (`sub` UUID, `role`, shared Compose `JWT_SECRET`); agree and **test** Ticketing signature/expiry/allowed-algorithm/role validation with Core-issued tokens.
4. Choose/implement the payment simulator (none found in the snapshot) behind the `PaymentGateway` port, in-process or separately deployed as agreed; test approval/rejection/timeout and define reconciliation/compensation before Scenario 5. A missing external HTTP endpoint is not itself a blocker.
5. Review the proposed persistence fields, internal purchase statuses, catalogue price snapshot and future validity ownership.
6. Map each design element to a concrete task in `tasks.md`, then document at least two **real** review findings and their dispositions in `review.md` as required by PL6.
