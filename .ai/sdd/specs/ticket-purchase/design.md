# Technical Design: Ticket Purchase & Issuance

**PR #9 catalogue bootstrap — locally validated 2026-11-23:** Full Maven verify plus Checkstyle/PMD: **156 tests PASS, zero failures/errors/skips, BUILD SUCCESS**. The rebuilt local Ticketing service is healthy; the catalogue API exposes all four V3 types and preserves the older local demo row. Three Playwright API cases passed; after installing the missing Chromium executable, the UI purchase/new-login case passed separately. The Notifications-outage case was intentionally skipped in this run. Shared dev deployment, the new commit's CI and overall PR approval remain pending; the simulator restart limitation is unchanged.

**Feature Name:** Ticket Purchase & Issuance  
**Directory:** `.ai/sdd/specs/ticket-purchase/design.md`  
**Branch:** `4-feat-ticket-purchase`  
**SDLC Phase:** PL6 — Part 3: Preliminary Design  
**Status:** Local TKP-15 validation checkpoint complete (2026-11-21): full Ticketing Maven verify **153/153 PASS**, frontend **54/54 Vitest PASS**, post-wording TypeScript/Vite build and ESLint PASS, default real-stack Playwright **4 PASS + 1 opt-in SKIP**, separate Notifications-outage run **1 PASS**, and completed-ticket restart/SQL/browser reread PASS. **TKP-16 CI/CD, team approvals and simulator restart-safe recovery of uncertain payments remain open.** This is not blanket production or all-scenarios live-E2E approval.
**Specification baseline:** [`requirements.md`](requirements.md), `REQ-TKP-01`–`REQ-TKP-12`, Acceptance Scenarios 1–11  

**Source hierarchy:** The official *Automated Software Engineering Course Project 2026/2027* statement is authoritative (Technical Description and Communication/Integration, pp. 7–9). `REQ/REQUISITOS.md` is the team's refinement (`RF-018`–`RF-026`, relevant RNF and AS entries). `.ai/steering/{product,tech-stack,conventions,principles}.md` records adopted project conventions. **Proposed implementation details in this document are not new official requirements or approved team decisions.**

**Feature boundary:** Authenticated passenger selects a configured ticket type, makes a **simulated** payment, receives a ticket if the purchase succeeds, and consults their own tickets. Ticket validation, journey consumption, staff catalogue administration, trip occupancy, and notifications belong to other features. The initial PL7 vertical slice is **Scenario 1**, subject to confirmation of the one-ticket-per-request proposal (`DEC-TKP-01`) and the simulator/authentication interfaces.

**Working baseline — 2026-11-20:** The feature author authorizes a provisional **test-first** implementation using one ticket per request, initial state `COMPRADO` and the proposed purchase/list routes and DTOs (`DEC-TKP-01/02/03`). This is not team approval; record it for review before the PR. The Scenario 1 fixture uses a Core-shaped signed JWT and a proposed test-only approved-payment setting; it does **not** prove real Core session/revocation checks or a functioning simulated-payment adapter.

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
    SVC -->|"Approved / rejected / uncertain outcome; transport TBD"| SIM["PaymentGateway port + in-process simulator<br/>provisional; Spring-managed; not durable"]
    CORE["Core: JWT issuer / user authority"] <-.->|"Signed JWT + GET /api/v1/auth/me for revocation"| CTRL
    SVC -.->|"Only if event required: Transactional Outbox"| OUT[("Local outbox")]
    OUT -.->|"Future publisher"| MQ["RabbitMQ"]
```

| Component | Responsibility | Boundary / status |
|---|---|---|
| **React SPA** | Show available ticket types/prices; submit a purchase; display payment/purchase status and the passenger's tickets. Use TanStack Query for server state and existing Zustand auth state. | Shared passenger web app; not a new separately deployed UI. **Implemented in TASK-TKP-14; awaiting frontend tests and deployed confirmation.** |
| **Nginx** | Route `/api/v1/ticketing/` to the Ticketing backend; propagate correlation identifiers and standard request headers. | This prefix exists in the examined repository (`listen 80` / HTTP in dev); HTTPS/TLS is a **production goal, not currently implemented**. The generic `/api/v1/{resource}` text in `conventions.md` needs a team-level clarification for service-prefixed routes. |
| **Core Service** | Own users, roles and JWT issuance. | Core is **not** queried via `core_db` from Ticketing. Core `JwtTokenProvider.java` emits `sub` = user UUID, `role`, `exp` (24 h by default) and now `ver` (per-user token version); Core invalidates tokens at logout by incrementing the stored version. Compose supplies the same `JWT_SECRET` variable to both backends. A Ticketing validator that checks ONLY JWT signature/expiry would accept a revoked session. The implementation approach now aligns local JJWT verification with `GET /api/v1/auth/me` for the current `tokenVersion`, without querying `core_db`. `signWith(signingKey)` does **not** fix HS256; the verifier accepts the signed HMAC algorithms compatible with Core. **Local Ticketing security tests passed on 2026-11-20 (15 new tests within 33/33 selected), using a Core HTTP test double. Actual Core login/logout and deployed service-to-service verification remain pending.** |
| **Ticketing Controller + DTOs** | Validate request body and headers, authenticate/authorize passenger, return the standard JSON error contract, avoid exposing persistence entities. | Java records, reusable idempotency-header validation and `@RestControllerAdvice` **implemented and locally tested in TASK-TKP-06**; the read-only catalogue controller is prepared in TASK-TKP-07, while purchase/ticket business controllers remain **to implement**. |
| **Ticketing purchase orchestration** | Ensure idempotency, call the configured simulated payment boundary, issue a ticket only on confirmed success, track pending/failure/recovery outcomes. | **TASK-TKP-09 atomic PostgreSQL claim locally verified (81/81 selected tests).** TASK-TKP-10 workflow and atomic issuance prepared (16 new tests; Maven pending). Saga/reconciliation still to implement. |
| **Catalogue/ticket query services** | Read configured types and list only tickets belonging to the authenticated passenger. | Staff catalogue modifications are another feature. |
| **PostgreSQL `ticketing_db`** | Persist catalogue, purchases, issued tickets and recovery metadata. | Own logical DB in the existing shared PostgreSQL Docker container; Flyway-managed schema. |
| **Simulated Payment Gateway** | Return controlled approved/rejected/ambiguous outcomes and expose operation lookup and technical reversal for subsequent orchestration. | `PaymentGateway` port and provisional Spring in-process adapter prepared in TASK-TKP-08; configurable mode/latency. Registry is **in-memory**, not restart-safe; architecture and a durable Saga/reconciliation strategy are pending review. No external HTTP contract exists. |
| **RabbitMQ / Outbox** | Publish reliable domain events **if** another component has a documented need to consume purchase events. | Team's cross-service pattern is outbox + RabbitMQ, but **no new `purchase.*` event is justified merely by this feature**. This is a conditional integration point, not a new required component. |

**Historical implementation checkpoint before frontend verification (2026-11-21):** Flyway V1/V2, JPA, Core-backed JWT security, catalogue, in-process simulator, idempotent purchase claim, purchase REST API, transactional issuance, controlled recovery and passenger-owned ticket queries are implemented. The most recent developer-selected Maven suite **passed 152/152 tests** at 12:47 UTC (PostgreSQL 16/Testcontainers; Core identity mocked in HTTP integration tests), including the historic Scenario 1 test-first acceptance case. TASK-TKP-14 shared React frontend code is now prepared, using existing auth/session UI and Tailwind conventions; source includes 17 new frontend tests but no observed Vitest/build/lint or deployed browser result. Real Core/Ticketing/Nginx/Notifications integration, manual user journey, in-memory simulator restart recovery and DEC-TKP-01–04 remain open for team review.

---

## 2. Relevant Domain Entities & Data Structures

### 2.1 Database schema — PostgreSQL `ticketing_db` (Flyway V1 implemented; future behavior provisional)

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

**Catalogue bootstrap/test fixtures (PR #9 review, 2026-11-23):** V1/V2 remain immutable. The new `V3__seed_ticket_catalogue.sql` inserts missing `SINGLE_JOURNEY`, `TEN_JOURNEYS`, `DAILY_24H` and `MONTHLY_PASS` codes into the runtime catalogue, following Core's versioned seed convention. Names start with `Demo -`; EUR 1.00/2.00/3.00/4.00 are illustrative amounts reused from the existing fixtures, not official fares. Journey limits remain 1/10/NULL/NULL and validity policies remain `PER_JOURNEY`/`FIRST_ACCEPTED_VALIDATION`; no expiry duration or activation logic is added. IDs use the existing database UUID default. `ON CONFLICT (code) DO NOTHING` preserves existing IDs, names, prices, policies, availability, timestamps and purchase references. The historical `DEMO_SINGLE_1` row, if present, is retained as a separate local row. No users, purchases or tickets are seeded. The migration is in the existing main Flyway location and therefore runs wherever this version is deployed, including local/dev; it is not restricted to the `dev` profile. Any production promotion must account for these explicitly illustrative defaults. Staff catalogue administration remains separate.

**Test isolation:** The existing test-only `db/fixtures/ticket_types.sql` clears `tickets`, `purchases` and `ticket_types` in its disposable test DB before loading its unchanged fixed IDs/values. The repository catalogue-list test also clears these tables inside its existing rollback transaction, preserving its original exact-list assertion. The existing purchase acceptance test already accepts an available configured single-journey type and stays unchanged. The new `TicketCatalogueSeedMigrationTest` bypasses these fixtures and applies the real migrations in isolated schemas to check a fresh database, a V2 upgrade with an existing purchase/ticket, and a rerun after price edits.

**Illustrative DDL fragment** (historical design sketch; **the implemented, authoritative migration is** `src/main/resources/db/migration/V1__create_ticketing_purchase_tables.sql`, which has been applied in local tests):

```sql
-- Illustrative sketch only; refer to the already implemented V1 migration for
-- the exact columns, keys, checks, indexes and default values.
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

### 2.2 Java / Spring Boot model (implemented classes and planned additions)

Feature-based packages under `DEV/services/ticketing/src/main/java/com/metroisjustabus/ticketing/` currently contain the following classes. The remaining paths are **proposed**, not existing files; preserve constructor injection and use DTO records instead of exposing JPA entities:

```text
catalogue/
  TicketType.java                  # implemented JPA entity
  TicketTypeRepository.java       # implemented
  TicketCatalogueService.java      # implemented read-only service (TASK-TKP-07)
  api/TicketCatalogueController.java # implemented GET endpoint (TASK-TKP-07)
  api/dto/TicketTypeResponse.java     # implemented DTO (TASK-TKP-06)
purchase/
  Purchase.java                    # implemented JPA entity
  PurchaseRepository.java          # implemented
  api/PurchaseController.java      # planned
  api/dto/CreatePurchaseRequest.java # implemented contract (TASK-TKP-06)
  api/dto/PurchaseResponse.java    # implemented contract (TASK-TKP-06)
  PurchaseOperationService.java     # implemented atomic PostgreSQL claim (TKP-09)
  PurchaseClaimResult.java          # implemented claim snapshot (TKP-09)
  PurchaseWorkflowService.java      # prepared orchestration (TKP-10; tests pending)
  PurchaseIssuanceService.java      # prepared transactional issuance (TKP-10)
  PurchaseProcessingResult.java     # prepared internal workflow snapshot (TKP-10)
  IssuedTicketResult.java           # prepared internal ticket result (TKP-10)
  payment/PaymentGateway.java       # implemented replaceable port (TKP-08)
  payment/SimulatedPaymentGateway.java # implemented in-process adapter (TKP-08)
ticket/
  Ticket.java                      # implemented JPA entity
  TicketState.java                 # implemented enum, RF-025 values provisional
  TicketRepository.java            # implemented
  api/TicketController.java        # planned
  api/dto/TicketSummaryResponse.java # implemented DTO (TASK-TKP-06)
security/
  TicketingJwtVerifier.java        # implemented
  CoreIdentityClient.java          # implemented
  TicketingAuthenticationFilter.java # implemented
  TicketingPrincipal.java          # implemented
  TicketingSecurityConfiguration.java # implemented
```

**Domain distinction:** `PurchaseStatus` represents the **payment/purchase operation** (internal proposed states such as `PENDING_PAYMENT`, `PAYMENT_CONFIRMED`, `COMPLETED`, `REJECTED`, `RECOVERY_REQUIRED`, `COMPENSATED`). `TicketState` represents the **five ticket states from `RF-025`/`AS-08`**: `COMPRADO`, `ATIVO`, `ESGOTADO`, `EXPIRADO`, `CANCELADO`; `tech-stack.md` names the corresponding states `BOUGHT`, `ACTIVE`, `DEPLETED`, `EXPIRED`, `CANCELLED`. **These are alternative labels, not additional states.** Keep the RF-025 values in this draft pending agreement on one canonical DB/API encoding or a documented Java mapping. Purchase statuses and ticket states are **not interchangeable**. Internal purchase statuses are an unapproved proposal; finalize transitions in review before implementation.

**TASK-TKP-10 transaction boundary (developer verified in 97/97 selected tests, 2026-11-21):** `PurchaseWorkflowService.purchase(verifiedPassengerId, ticketTypeId, idempotencyKey)` obtains an atomic, committed TKP-09 claim. For its first invocation only, it calls the server-controlled `PaymentGateway` with the persisted operation ID and price snapshot **outside** any database transaction. A confirmed approved result is passed to `PurchaseIssuanceService.finalizeApproved(...)`, which holds a pessimistic purchase-row lock and, in one local transaction, sets `purchases.status = COMPLETED` and inserts one `tickets` row with initial `COMPRADO` state. A repeated completed purchase reads the previously issued ticket without reauthorizing. Rejected/unknown outcomes remain unissued and pending for TASK-TKP-12 recovery/failure-state handling; a DB finalization error rolls back completion but leaves a potentially approved payment that **requires compensation/reconciliation**. There is no real Core→Ticketing HTTP E2E evidence yet; TASK-TKP-11 now prepares the purchase REST endpoint, but the owned-ticket GET endpoint is not implemented.

### 2.3 Data Transfer Objects (provisional contracts; code prepared in TASK-TKP-06)

The following Java **records now exist** (not endpoints) in the Ticketing service:

- `purchase/api/dto/CreatePurchaseRequest.java`: `@NotNull UUID ticketTypeId` (one ticket type per purchase request, provisional `DEC-TKP-01`). **No `passengerId`, amount, price or payment data are accepted as trusted purchase input.**
- `purchase/api/dto/PurchaseResponse.java`: `UUID purchaseId`, `String purchaseStatus`, nullable `UUID ticketId`, nullable `String ticketState`, `String amount`, `String currency`. Current illustrative success fields are **provisional (`DEC-TKP-03`)**; no replay/pending status or outcome is frozen (`DEC-TKP-04`). Amount uses a decimal **string** to preserve the price representation shown in the draft example.
- `ticket/api/dto/TicketSummaryResponse.java`: `UUID ticketId`, `UUID ticketTypeId`, `String ticketTypeName`, `String state`, nullable `Integer remainingJourneys`, nullable `Instant firstValidatedAt`, nullable `Instant expiresAt`; maps from `Ticket` without exposing `passengerId` or the JPA entity.
- `catalogue/api/dto/TicketTypeResponse.java`: `UUID id`, `String code`, `String name`, `String price`, `String currency`, nullable `Integer journeyLimit`, `String validityPolicy`; maps persisted `TicketType.priceAmount` using `BigDecimal.toPlainString()` rather than inventing fares. **`validityPolicy`** reflects the actual `ticket_types.validity_policy` column (`PER_JOURNEY` versus `FIRST_ACCEPTED_VALIDATION`) and avoids the ambiguous draft label `validityStartsAt` for journey-limited tickets; confirm the public field names with the team before PR.

The reusable `purchase/api/IdempotencyKeyValidator.java` rejects null/blank or longer-than-255-character values without silently normalizing the **opaque** key. **TASK-TKP-11 now binds `@RequestHeader("Idempotency-Key")` as required in the production purchase controller**, with the validator enforcing the opaque value unchanged. The older TASK-TKP-06 tests still use their own test-only probe for DTO-level coverage.

`api/ApiErrorResponse.java`, `api/TicketingApiException.java` and `api/TicketingExceptionHandler.java` implement the project error envelope `{ "error": { "code": "...", "message": "..." } }`. Jakarta validation and malformed requests use `400`, explicitly raised not-found/conflict/business errors use `404`/`409`/`422`, and unexpected errors have an opaque `500` response. The JWT filter from TASK-TKP-05 continues to handle `401`/`403`/`503` using the **same envelope**. The 15 new DTO/error contract tests passed locally in a selected run of 48 tests on 2026-11-21. The real purchase API is now prepared in TASK-TKP-11, with Maven validation pending.

These are **not new requirements imposed by the course**. The API fields/path are a provisional feature-level contract. The replay and pending-response semantics (`DEC-TKP-04`) and simulated-payment decision are still subject to team agreement.

---

## 3. Interfaces & Component Interactions

**All endpoint paths and response details below are proposals (`DEC-TKP-03`, `DEC-TKP-04`) based on the existing Nginx `/api/v1/ticketing/` route.** They are not exact interfaces specified by the course statement and must be confirmed by the group before implementation.

### Route: `GET /api/v1/ticketing/ticket-types` — catalogue read

- **Purpose:** Provide the four staff-configured ticket categories and their current prices/conditions (`REQ-TKP-01`, Scenario 8).
- **Request:** No body. The current Ticketing security configuration already permits anonymous GET on this route, which the TASK-TKP-07 controller preserves. **The team must still confirm public-versus-authenticated catalogue browsing during review**; purchase and personal ticket browsing always require authentication. The route is read-only and returns only available, stored types, ordered by code; zero available records return `[]`. The endpoint never inserts data. V3 separately bootstraps demo catalogue entries as described above; it does not establish official prices.
- **Proposed response `200 OK`:**

```json
[
  {
    "id": "b24712cf-fc1c-4c55-94ae-ea1732f818a1",
    "code": "DAILY_24H",
    "name": "Daily pass (24 hours)",
    "price": "4.00",
    "currency": "EUR",
    "validityPolicy": "FIRST_ACCEPTED_VALIDATION"
  }
]
```

The amount/currency here are **illustrative test data**, not a mandated ticket price or currency. All four team-defined types must be represented by the catalogue in Scenario 8.

### Route: `POST /api/v1/ticketing/purchases` — purchase request

- **Headers:** `Authorization: Bearer <JWT>`, `Idempotency-Key: <opaque-key>`, optional `X-Correlation-ID`, `Content-Type: application/json`.
- **Identity (TASK-TKP-05 implemented; local tests passed):** Core-issued JWTs carry `sub` (UUID), `role` and `ver`, and use Compose-shared `JWT_SECRET`. Ticketing checks the HMAC signature/expiry/claims locally, then calls Core `/api/v1/auth/me` to enforce logout revocation. It compares the Core-reported `id`/`role` with the signed claims and builds a server-side principal. Allowed JJWT HMAC algorithms track the key size (`signWith(signingKey)`); real Core-issued-token compatibility remains an integration test, not yet claimed as passing.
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

**TASK-TKP-11 prepared implementation (HTTP statuses provisional, pending team `DEC-TKP-04` review and local Maven):** `PurchaseController` takes only the authenticated Core-verified `TicketingPrincipal.userId()` plus the validated `CreatePurchaseRequest` and exact `Idempotency-Key` header. It delegates the durable claim/payment/finalization to `PurchaseWorkflowService` and retrieves the persisted purchase snapshot (amount/currency) when constructing `PurchaseResponse`. First fully completed request uses `201`; completed replay with identical key/body uses `200`; a still-pending first request or replay uses `202`, with null ticket ID/state; key reuse with changed body uses `409 IDEMPOTENCY_KEY_REUSED`; unavailable/nonexistent new ticket type uses `404 TICKET_TYPE_NOT_FOUND`; definite immediate payment refusal uses `422 PAYMENT_REJECTED`. Unexpected exceptions use the existing opaque `500` handler. These statuses are not mandated by the official enunciado and must be confirmed with the team. No ticket is issued without confirmed approval; no request accepts client-asserted passenger ID/amount/payment details. The current TASK-TKP-10 workflow still leaves definitive rejections and ambiguous/exceptional payments in `PENDING_PAYMENT` for TASK-TKP-12 recovery, so HTTP 422 does not imply a durable REJECTED state yet. One simulated HTTP success plus replay, and 19 controller/DB/security tests, are prepared; tests not yet executed. Existing Nginx route and forwarded headers were read in repository configuration; deployment/live reverse proxy was not tested.

### Route: `GET /api/v1/ticketing/tickets` — my tickets

- **Headers:** Valid passenger JWT; no `passengerId` supplied by the client.
- **Query:** `WHERE passenger_id = :authenticatedPassengerId` in Ticketing's own DB (`REQ-TKP-08`, Scenario 6).
- **Proposed response `200 OK`:** a list of `TicketSummaryResponse` objects containing type, state, remaining journeys when relevant, and available validity information. For a not-yet-activated pass, `firstValidatedAt` and `expiresAt` may be `null` rather than inventing a start date.
- **Authorization:** A passenger must not retrieve another passenger's tickets by changing request parameters, path variables, or client-side state.
- **TASK-TKP-13 prepared implementation:** `PassengerTicketsController` obtains only `@AuthenticationPrincipal TicketingPrincipal.userId()` (already verified locally and by Core), delegates to `PassengerTicketQueryService.listForPassenger`, and returns the existing `TicketSummaryResponse` as a JSON array with `Cache-Control: no-store`. The JPA repository uses `findByPassengerIdOrderByCreatedAtDesc` with `@EntityGraph(attributePaths = "ticketType")` to keep the owner condition in SQL and materialize ticket-type names within the read-only transaction. Query/header `passengerId` values are ignored rather than trusted. Empty collection returns `[]`; first validation/expiry and unconstrained pass journeys stay nullable. No DB schema change or ticket activation is performed. This is still pending the developer's Maven run and `DEC-TKP-03` team contract confirmation.

### Simulated payment boundary: `PaymentGateway` port — implementation choice pending

The application-facing boundary should be explicit, e.g. a call with **stable purchase/payment operation ID, amount, currency, and correlation ID**, yielding a documented distinction between:

1. **Approved** — confirmed simulated payment, proceed to issue.
2. **Rejected** — definitive refusal, do not issue.
3. **Unknown/timeout** — outcome cannot be inferred from the transport error; query/reconcile before retrying any financial effect.

A **compensation/reversal** or equivalent deterministic reconciliation facility is needed to meet `RF-023` when payment was approved but issuance fails. **Do not assume these simulator capabilities already exist.** No payment simulator implementation or HTTP endpoint was found in the updated ZIP. The team may implement an **in-process simulator behind this Java port**, or choose a separate service if justified; the assignment does not require a remote HTTP hop. Unit tests may replace this boundary with a controlled test double, but PL7 integration evidence must exercise the **configured simulated implementation** or document the blocker honestly.

### Inter-service and asynchronous interfaces

- **Core (integration approach aligned 2026-11-20):** Ticketing validates Core-compatible HMAC JWT signature, expiry, `sub` UUID, `role` and `ver` locally, then queries the **existing** `GET http://core:8080/api/v1/auth/me` with the bearer token to confirm it has not been revoked after logout. Compare the returned user ID and role with the signed claims; take the principal from that verified identity, never from client-supplied passenger IDs. `401` from Core rejects the token; transport/5xx/malformed response returns `503` (fail closed). Forward a safe `X-Correlation-ID`, use bounded timeouts, and make no direct query to `core_db`. Docker Compose provides Core DNS; `CORE_BASE_URL` overrides it for non-Compose runs. The cost is a synchronous Core availability dependency for protected operations; test the real Core login/logout flow before integration sign-off.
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
    API->>API: Verify JWT HMAC/expiry/claims locally
    API->>Core: GET /api/v1/auth/me (Bearer JWT; version check)
    Core-->>API: 200 verified user or 401 revoked
    API->>API: Match Core id/role and enforce passenger role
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
| **Payment boundary** | **Provisional implementation prepared in TASK-TKP-08:** replaceable `PaymentGateway` Java port + in-process Spring simulator, configured APPROVE/REJECT/TIMEOUT_BEFORE_PROCESSING/TIMEOUT_AFTER_APPROVAL with optional latency. This is not proof of durability or cross-service integration. | Confirm approve/reject/timeout, stable operation identity and compensation/reconciliation capabilities before integrated failure claims. No external HTTP service is prescribed; no real provider. |
| **Saga / recovery** | **Existing team requirement; proposed mechanics:** persist pending operation, handle confirmed/unknown outcomes, recover or compensate. | Replaces 2PC; details are contingent on payment simulator support. |
| **Events and outbox** | **Conditional:** outbox only for a documented producer/consumer event contract. | Team mandates outbox for cross-service events but this feature does not establish a consumer. Avoid overengineering. |
| **Ticket validity** | **Existing:** pass validity begins on first accepted validation; purchase cannot activate it. | Exact single/10-journey expiry and monthly-period semantics belong to catalogue/validation decisions. |

**Decision boundary for PL7 Scenario 1:** The team should approve purchase cardinality, initial ticket state and the chosen simulated payment boundary. Core JWT `sub`/`role` claims and Compose `JWT_SECRET` wiring are **observed code facts**, not open identity-schema questions; validating the prepared Ticketing verifier against a real Core-issued JWT and logout remains outstanding. Reconcile `RF-025` vs. `tech-stack.md` state labels before freezing the enum/API. Other choices (event contracts, retention, catalogue administration, month interpretation) can remain deferred until their scenarios are implemented.

---

## 6. Failure Handling, Security & Consistency Considerations

### 6.1 Security and account isolation (`REQ-TKP-02`, `REQ-TKP-08`)

- Validate JWT signature, accepted HMAC algorithm/key, expiry, `sub`, `ver` and `role` in Ticketing, then ask Core `/api/v1/auth/me` to check server-side revocation. Core uses JJWT `signWith(signingKey)` (algorithm selected from secret length); do not force HS256. Match the response identity/role to the signed claims. Reject malformed/expired/revoked tokens with `401`, valid staff credentials on passenger-only endpoints with `403`, and Core transport/server failures with `503` (never authorize on failure).
- Obtain passenger UUID from the verified JWT `sub`. Never accept `passengerId` in a purchase request as proof of ownership; scope ticket queries at repository level.
- Configure secrets via environment variables / CI secrets, never hard-code them or print JWT/payment-sensitive data in logs. The shared development `JWT_SECRET` default is **not a production secret**; verify strong injected values and no unintended HTTP Basic/form login behavior before deployment. Inherit the correlation-ID and structured JSON logging convention.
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
- Tickets record owner UUID and state; types/validity metadata do not depend on the current mutable catalogue price. Do not start a time pass at purchase. **Current V1 limitation (the TASK-TKP-10 issuance service reads owner/type from the locked purchase, but DB-wide matching constraints are still absent):** the separate ticket `passenger_id` and `ticket_type_id` foreign keys do not, by themselves, prove equality with the referenced purchase owner/type. Enforce and test this invariant in the transaction/service boundary (or consider a team-reviewed DB constraint); do not modify the already applied V1 silently.
- Do not claim cross-service atomicity via PostgreSQL because Core and Ticketing have separate logical databases. Use contracts, stable identifiers and eventual/compensating mechanisms where needed.

### 6.4 Verification strategy and traceability (PL7 planning only)

This design document does not itself constitute test evidence. **Actual PL7 local results are recorded in `validation.md`:** Scenario 1 observed RED (404 vs 201); 10/10 schema/configuration tests passed for TASK-TKP-03; 18/18 repository/schema/configuration tests passed for TASK-TKP-04; and 33/33 selected security/regression tests passed for TASK-TKP-05. These are successive overlapping runs, **not 61 distinct tests**. The completed purchase scenario, real payment simulator and live Core login/logout verification are still pending.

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

**PL7 constraints:** JUnit 5, MockMvc, PostgreSQL/Testcontainers for integration, React Vitest/Testing Library and Playwright as appropriate. Test identifiers follow `Method_Scenario_ExpectedResult`. Actual Java test identifiers are retained in `tasks.md`/`validation.md`; keep future tests and their documentation synchronized. A mocked Core HTTP interaction is not proof of live logout revocation, and missing payment-simulator/system integration remains **not run**, not passed.

### 6.5 Review checklist before using this as the PL7 baseline

1. Confirm `DEC-TKP-01` (one ticket/request), `DEC-TKP-02` (new ticket `COMPRADO`) and the canonical persisted/API state naming (`RF-025` Portuguese versus `tech-stack.md` English).
2. Confirm `DEC-TKP-03`/`DEC-TKP-04`: resource paths, retry response, key scope/retention, pending outcome representation.
3. Reuse the verified facts from Core JWT issuer (`sub` UUID, `role`, shared Compose `JWT_SECRET`); **test** prepared Ticketing signature/expiry/allowed-algorithm/role checks with Core-issued tokens and the `/auth/me` logout revocation contract.
4. Choose/implement the payment simulator (none found in the snapshot) behind the `PaymentGateway` port, in-process or separately deployed as agreed; test approval/rejection/timeout and define reconciliation/compensation before Scenario 5. A missing external HTTP endpoint is not itself a blocker.
5. Review the proposed persistence fields, internal purchase statuses, catalogue price snapshot and future validity ownership.
6. Map each design element to a concrete task in `tasks.md`, then document at least two **real** review findings and their dispositions in `review.md` as required by PL6.

### TASK-TKP-08 implementation checkpoint (2026-11-21; 69/69 selected tests PASS)

The team-defined `RF-021` requires an injectable simulated gateway, while the official statement permits teams to decide how to divide components, provided the overall system remains distributed. The feature author **provisionally** chose an in-process Java adapter behind `PaymentGateway` to avoid inventing an HTTP contract; `tech-stack.md` and the production Compose override still reference a possible external simulator, so this architecture is not treated as approved before PR.

`SimulatedPaymentGateway` stores simulator operations in a process-local concurrent map, keyed by stable operation UUID. The same operation ID cannot change amount/currency, concurrent duplicate calls do not create a second simulated effect, unknown results are never implicitly approved, and `lookup` supports explicit reconciliation after timeout-after-approval. `reverse` offers an idempotent **technical** reversal primitive; this does **not** implement the Saga or persistent compensation guarantee. No real payment provider, client-controlled approval or payment API endpoint was added. The configured test adapter is covered by 15 prepared tests; 69 selected tests, including all 15 payment-simulator tests, were observed passing in the user-provided Maven log.


### TASK-TKP-09 implementation checkpoint (2026-11-21; Maven pending)

`PurchaseOperationService.claim(verifiedPassengerId, ticketTypeId, opaqueKey)` owns the **durable operation reservation only**. It uses an explicit independent `TransactionTemplate` (`REQUIRES_NEW`, PostgreSQL `READ_COMMITTED`) with a prior scoped lookup and atomic `INSERT ... ON CONFLICT (passenger_id, idempotency_key) DO NOTHING`. This deliberately relies on the unique constraint already created by Flyway V1; **no migration or lease column is necessary** for first-writer-wins coordination. In the claim transaction it snapshots the configured price/currency, creates UUIDs for purchase and payment operation, then reads the persisted winning row. Replays preserve original purchase/payment identities even if the catalogue changes. A canonical SHA-256 fingerprint is derived from the **currently sole** request-body field `ticketTypeId`; adding body fields later must update canonicalization deliberately. Same key with a different fingerprint produces `IdempotencyPayloadMismatchException`, a domain exception with **no frozen HTTP status** (`DEC-TKP-04`).

Only a newly inserted result sets `mayInitiatePayment()` true. The future `TASK-TKP-10` orchestration must use this decision to avoid second payment authorization. The claim itself makes no payment call; the database transaction closes before any gateway interaction. A crash after a successful claim can leave `PENDING_PAYMENT` indefinitely. There is **no automatic lease expiry/re-dispatch**, because that could create financial duplication while the simulator remains in-memory. `TASK-TKP-12` must explicitly reconcile/recover uncertain states and compensate inconsistencies. Existing `tickets.purchase_id UNIQUE` limits direct concurrent ticket inserts to at most one but does not implement issuance/finalization. Tests `PurchaseOperationClaimIntegrationTest` (12 methods) require local Maven and Testcontainers execution; 69/69 is only the previously confirmed TASK-TKP-08 selected run.


### TASK-TKP-12 — implemented failure/recovery slice (2026-11-21; tests pending)

**Authority:** team RF-021/022/023, RNF-006/007/008 and feature `REQ-TKP-03/05/07/12` and Scenarios 3/4/5/9/10. This is a provisional engineering implementation of the required Saga **not approval of G2/G4**. No passenger refund product flow, distributed 2PC, Notifications dependency, or new external provider API is introduced.

**Persisted purchase statuses:**

| Status | Meaning / allowed next step |
|---|---|
| `PENDING_PAYMENT` | Durable first-writer purchase claim; the only request eligible to initially call `authorize` |
| `PAYMENT_UNKNOWN` | Timeout/communication failure or unverifiable provider lookup; no ticket; reconcile via `lookup` only |
| `REJECTED` | Provider refusal verified, terminal without ticket; same-key replay remains a non-success response |
| `PAYMENT_APPROVED` | Confirmed approval/reference persisted before ticket finalization; finalization may create `COMPLETED` + one ticket |
| `COMPENSATING` | Confirmed approval but failed issuance; reversal intent persisted **before** external `reverse` |
| `COMPENSATION_PENDING` | Reversal not verified (including provider `NOT_FOUND` or exception); no sale or refund claimed |
| `COMPENSATED` | Provider confirmed `REVERSED` or `ALREADY_REVERSED`; terminal without ticket |
| `COMPLETED` | Approved payment with exactly one persisted ticket, atomically finalized in TKP-10 |

**Coordination:** Flyway V2 adds `recovery_attempts`, `recovery_lease_token`, `recovery_lease_until`; existing `updated_at`, unique `(passenger_id, idempotency_key)`, unique payment operation and ticket-per-purchase remain. A short `REQUIRES_NEW` lease transaction increments attempts (provisional default max **3**, lease **120s**) and commits **before** provider I/O. A separate short transaction releases the lease using its token; a recovered worker with an expired/stolen lease cannot clear a newer token. `lookup` and technical `reverse` are external to DB transactions. Purchase-row locks guard updates and issuance; a completed purchase is never compensated by this flow. The worker scans up to 20 aged operations (30 seconds), opt-in `PURCHASE_RECOVERY_SCHEDULER_ENABLED=true`, default **false** until team review. Explicit `reconcile(purchaseId)`/`reconcileDue(...)` support controlled integration tests and operational invocation; no public recovery HTTP endpoint is introduced. After max attempts, the unresolved operation remains in a recoverable-labelled state but requires **manual/operator intervention** (no unbounded loop and no silent success).

**Provider uncertainty:** `NOT_FOUND` cannot be treated as rejection because the in-process simulator loses its map on restart. Do **not** replay `authorize` on an uncertain purchase. Verified `APPROVED` with a valid reference can complete the ticket transaction; if finalization fails, record `COMPENSATING` and attempt reversible compensation, keeping `COMPENSATION_PENDING` on unknown reversal. A payment timeout alone never emits a ticket. A verified provider reversal is not a customer-refund workflow. The existing simulator does **not** guarantee recovery across its own restart; this remains a blocked deployment-level concern pending G2 and an appropriate persistent/external provider choice.

**Scope of evidence:** The developer executed the selected TKP-12 Maven suite with PostgreSQL 16/Testcontainers and confirmed **137/137 tests, zero failures/errors/skips, `BUILD SUCCESS` (2026-11-21 12:31:37 UTC)**. This includes the 20 recovery tests and preexisting regressions; it is not a deployed real Core/Notifications/Compose integration or evidence of recovery after in-process simulator restart. `validation.md` includes the observed result and the pending TKP-13 test command.


## TASK-TKP-14 — Shared React UI implementation (2026-11-21, prepared)

- **Routes:** public `/tickets/catalogue`; passenger-only `/tickets/checkout/:ticketTypeId` and `/tickets` (My Tickets). Existing `/lines`, `/login`, `/register`, `/dashboard` are unchanged. Minimal shared edits to `App.tsx` and `Navbar.tsx` only.
- **Style:** unchanged React 19 + Tailwind design language: `bg-gray-50`, white bordered `rounded-xl` cards, `text-gray-900`, gray secondary text, existing blue `Button`, shared `Alert`. Screens remain English. Small dismissible toast is built on the already existing Alert component; no dependency or new design system.
- **API contracts (actual Java records):** `GET /api/v1/ticketing/ticket-types` returns `[{id,code,name,price,currency,journeyLimit,validityPolicy}]`; `POST /api/v1/ticketing/purchases` accepts `{ticketTypeId}` with `Authorization` + `Idempotency-Key`, returns `{purchaseId,purchaseStatus,ticketId,ticketState,amount,currency}` (201 new/200 replay/202 pending); `GET /api/v1/ticketing/tickets` returns `[{ticketId,ticketTypeId,ticketTypeName,state,remainingJourneys,firstValidatedAt,expiresAt}]`. Zod checks responses and the existing `{error:{code,message}}` error envelope is shared.
- **State:** TanStack Query owns catalogue, purchases and ticket list. Existing Zustand auth store supplies JWT + user role; no duplicate login/session or server-persisted tickets in Zustand. Server is sole authority for ownership. Query cache for My Tickets is separated by user ID, invalidated after successful issuance and cleared by the existing logout flow.
- **Idempotency:** create one random key per passenger/type/purchase intent and retain it in sessionStorage over refreshes, HTTP failures or status 202. React Query mutations have `retry:false`. A terminal rejected/compensated operation requires explicit **Start a new purchase** before a different key can be created. Successful purchase clears the old intent and replaces the action with **View My Tickets**. A 202 or network error is **never** displayed as a confirmed issued ticket; client retry does not itself run backend recovery or promise a payment reversal.
- **Dependencies/limits (updated 2026-11-23):** The purchase UI is unchanged. Runtime demo catalogue entries now come from V3; actual prices remain database configuration. A real full-stack purchase uses the existing Compose/Nginx runtime. The earlier TKP-14 preparation-only test status is historical: 54 frontend tests, build and lint later passed, including after the 2026-11-21 rebase. The seed increment now has local Maven/static-analysis, runtime catalogue and Playwright evidence in `validation.md`; shared dev deployment and the new commit's CI remain pending. No Core, frontend, dependency, Compose or CI change is needed for the seed.


## Current local verification checkpoint — 2026-11-21

Local TKP-15 validation checkpoint complete (2026-11-21): full Ticketing Maven verify **153/153 PASS**, frontend **54/54 Vitest PASS**, post-wording TypeScript/Vite build and ESLint PASS, default real-stack Playwright **4 PASS + 1 opt-in SKIP**, separate Notifications-outage run **1 PASS**, and completed-ticket restart/SQL/browser reread PASS. **TKP-16 CI/CD, team approvals and simulator restart-safe recovery of uncertain payments remain open.** This is not blanket production or all-scenarios live-E2E approval.

`validation.md` final scenario matrix supersedes implementation-status wording in earlier dated checkpoints. All 12 requirements, 11 acceptance scenarios and 16 planned tasks are retained; no new business rules, fares, migration or feature scope were introduced by this documentation synchronization. Java tests use real PostgreSQL with controlled dependencies; live E2E evidence separately exercises Core/Nginx/Ticketing. Compensation/unknown-payment tests passing within one process do not establish durable recovery after simulator restart.
