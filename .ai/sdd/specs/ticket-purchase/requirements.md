# Feature Specification: Ticket Purchase & Issuance

**PR #9 catalogue bootstrap — locally validated 2026-11-23:** Full Maven verify plus Checkstyle/PMD: **156 tests PASS, zero failures/errors/skips, BUILD SUCCESS**. The rebuilt local Ticketing service is healthy; the catalogue API exposes all four V3 types and preserves the older local demo row. Three Playwright API cases passed; after installing the missing Chromium executable, the UI purchase/new-login case passed separately. The Notifications-outage case was intentionally skipped in this run. Shared dev deployment, the new commit's CI and overall PR approval remain pending; the simulator restart limitation is unchanged.

**Feature Name:** Ticket Purchase & Issuance  
**Directory:** `.ai/sdd/specs/ticket-purchase/requirements.md`  
**Branch:** `4-feat-ticket-purchase`  
**SDLC Phase:** PL6 — Part 2: Specification  
**Status:** V3 catalogue bootstrap locally validated (2026-11-23): 156 Java tests, Checkstyle/PMD, local runtime catalogue and four applicable Playwright cases PASS (API and UI in separate runs). Shared dev deployment, new-commit CI and PR approval remain pending. RF-023 uncertain-payment recovery after simulator restart and RF-026 validation ownership remain as documented.

---

## 1. Feature Overview & Scope

The **Ticket Purchase & Issuance** feature allows an **authenticated passenger** to select a ticket type from the staff-managed catalogue, request a simulated payment, and obtain a ticket associated with their account when the purchase succeeds. A passenger can subsequently consult their own acquired tickets and relevant validity information.

The feature belongs to the independently deployable **Ticketing & Validation Service**, which owns its `ticketing_db` database. It uses the existing passenger identity managed by the **Core Service**; the Ticketing Service must not create a second authoritative user database.

**In scope:**

- Read available ticket types and their configured prices for the purchase flow: single journey, 10 journeys, daily pass (24 hours), and monthly pass.
- Provide reproducible demo catalogue data for local/test/dev startup, as requested in PR #9 review; illustrative amounts are not official fares or a new pricing requirement.
- Purchase and issue a ticket for an authenticated passenger, using the team's simulated payment gateway.
- Persist the purchase outcome and issued ticket, retaining the link to the purchaser and the ticket type.
- Protect critical purchase requests against duplicate issuance when the same operation is retried.
- Handle failed or uncertain payments and issuance failures without leaving a permanently inconsistent purchase/payment/ticket outcome.
- Consult tickets belonging to the authenticated passenger, showing type, state, remaining journeys where applicable, and validity information.
- Preserve the ticket state and validity semantics required for later use by the separate validation feature.

**Out of scope for this bounded feature:**

- **Ticket validation at boarding**, consumption of journeys, and activation by first validation (`RF-027`–`RF-032`), except for preserving the fields and states needed by those operations.
- Staff-facing catalogue creation, price editing, and administration (`RF-019`, `RF-050`); the purchase flow consumes a catalogue maintained separately.
- Trip occupancy, capacity, disruption handling, subscriptions, and notifications.
- Real payment processing, refunds, ticket transfers, or a separate backoffice (`AS-02`, `AS-05`, `AS-23`).

**PL7 initial vertical slice:** One complete acceptance scenario: an authenticated passenger purchases **one** configured ticket with a successful simulated payment, receives an issued ticket, and the relevant purchase and ticket data are persisted. The single-ticket-per-request boundary is a **proposed feature-level decision** (`DEC-TKP-01`), not an official requirement; it requires team review. Payment failures, retries, and recovery must remain specified and are subsequent implementation/validation targets.

**PL7 implementation assumptions (2026-11-20; feature author, NOT team-approved):** For the initial test-first Scenario 1 only, proceed with `DEC-TKP-01` (one ticket per request), `DEC-TKP-02` (`COMPRADO` at issuance, not validated), and `DEC-TKP-03` (`POST /api/v1/ticketing/purchases`, `GET /api/v1/ticketing/tickets` with the proposed DTOs). They remain reviewable before PR; do not present them as requirements imposed by the course or approved team decisions. See `review.md` §1.1 for the provisional decisions and pending team confirmations.

---

## 2. Traceability to Project Statement

The **official assignment** (`Automated_Software_Development_Project_Complete.v1.1.pdf`) is the authoritative statement. `REQ/REQUISITOS.md` contains the team's more specific requirements and documented decisions; the latter must **not** be presented as verbatim assignment requirements.

| Source document | Section / ID | Source statement or team requirement relevant to this feature |
|---|---|---|
| Project Statement (p. 7) | Technical Description | “Ticket types may differ in their price, period of validity, conditions of use, or number of permitted journeys.” |
| Project Statement (p. 7) | Technical Description | “Passengers should be able to acquire tickets and consult the tickets associated with their account.” |
| Project Statement (p. 8) | Technical Description | The system should handle communication failures without unintended effects, such as issuing the same ticket more than once. |
| Project Statement (p. 8) | Communication and Integration | Requires explicit interfaces, handling of timeouts/unavailability, retries/duplicates, and consistency across components. |
| `REQ/REQUISITOS.md` | `RF-018`, `AS-06` | Four ticket types: single, 10-journey, 24-hour daily pass, monthly pass. |
| `REQ/REQUISITOS.md` | `RF-019`, `RF-050`, `AS-06` | Staff manages the ticket catalogue and fixed prices per type; administration is a dependency, not this feature's implementation scope. |
| `REQ/REQUISITOS.md` | `RF-020`, `AS-19` | Authenticated passengers can acquire tickets. |
| `REQ/REQUISITOS.md` | `RF-021`, `AS-05` | Payments use a simulated gateway with configurable failures. |
| `REQ/REQUISITOS.md` | `RF-022`, `RNF-007`, `AS-18` | Repeated purchase requests must not create duplicate ticket issuance; critical writes use `Idempotency-Key`. |
| `REQ/REQUISITOS.md` | `RF-023`, `RNF-008`, `AS-18` | Payment/issuance failures need compensation (Saga); no permanent paid-without-ticket or ticket-without-payment outcome. |
| `REQ/REQUISITOS.md` | `RF-024`, `RNF-010` | Passengers can consult only their own tickets, including type, state, remaining journeys, and validity. |
| `REQ/REQUISITOS.md` | `RF-025`, `AS-08` | States: `COMPRADO`, `ATIVO`, `ESGOTADO`, `EXPIRADO`, `CANCELADO`. |
| `REQ/REQUISITOS.md` | `RF-026`, `AS-07` | Single/10-journey tickets have an upper validity limit; passes' duration starts on first validation. Precise durations/edge cases need clarification. |
| `REQ/REQUISITOS.md` | `RF-016`, `RF-017`, `RNF-009` | Authentication and server-side role-based access control. |
| `REQ/REQUISITOS.md` | `RNF-004`, `RNF-006`, `RNF-013` | Failure isolation, timeout handling, and explicit interoperability contracts. |
| `REQ/REQUISITOS.md` | `RNF-011`, `RNF-014`, `RNF-015` | Correlation/observability, independent service persistence, and durability. |
| `.ai/steering/` | `product.md`, `tech-stack.md`, `conventions.md`, `principles.md` | Team-adopted service boundaries, technology choices, API/DB rules, reliability and testing practices. |

---

## 3. User Stories

### US-TKP-01: Purchase a Ticket

**As an** authenticated passenger,  
**I want to** select a ticket type and complete a simulated purchase,  
**So that I can** receive a ticket for later travel and validation.

### US-TKP-02: Consult My Tickets

**As an** authenticated passenger,  
**I want to** see the tickets associated with my account and their state, remaining journeys, and validity,  
**So that I can** understand what travel entitlement I possess.

### US-TKP-03: Safely Retry an Uncertain Purchase

**As an** authenticated passenger,  
**I want to** retry a purchase request after a communication problem without receiving duplicate tickets,  
**So that I can** recover from a failed or uncertain response safely.

---

## 4. Functional Requirements

**Provenance note:** The table below refines the cited project-level requirements for this bounded feature. Where a statement is a **proposed team implementation decision**, it is identified explicitly and must be reviewed before the PL6 baseline is approved.

| ID | Requirement Description | Priority | Origin |
|---|---|---|---|
| **REQ-TKP-01** | The purchase flow shall expose the four configured ticket types — single journey, 10 journeys, daily pass (24 h), and monthly pass — together with the current price and conditions needed to select a type. Only staff-authorized catalogue management can modify catalogue prices; that management UI/API is outside this feature. | **Must** | `RF-018`, `RF-019`, `AS-06`; catalogue read contract is a feature-level refinement. |
| **REQ-TKP-02** | Only an authenticated passenger shall be able to initiate a purchase. Identity and permissions shall be verified on the server; a client-supplied passenger identifier shall not be trusted as proof of ownership. | **Must** | `RF-016`, `RF-017`, `RF-020`, `RNF-009`; `.ai/steering/principles.md`. |
| **REQ-TKP-03** | A purchase shall use the configured **simulated payment gateway**, including its supported success, failure, and timeout behavior, without integrating a real payment provider. | **Must** | `RF-021`, `AS-05`; exact simulator contract remains open. |
| **REQ-TKP-04** | After a confirmed successful simulated payment and successful issuance, the system shall persist the purchase outcome and issue a ticket associated with the authenticated passenger and the selected ticket type. For the initial bounded scenario, one request issues one ticket (**proposed `DEC-TKP-01`**). | **Must** | `RF-020`, `RF-022`, `RNF-015`; proposed cardinality decision. |
| **REQ-TKP-05** | Critical purchase requests shall require an `Idempotency-Key` and shall not issue an additional ticket when the **same purchase operation** is retried with the same key, including after an uncertain client response. | **Must** | `RF-022`, `RNF-007`, `AS-18`. |
| **REQ-TKP-06** | A simulated payment that is definitively rejected shall not result in an issued usable ticket. The outcome shall be observable to the caller using the standardized API error contract; no successful purchase shall be reported. | **Must** | `RF-021`, `RF-023`; `.ai/steering/conventions.md`. |
| **REQ-TKP-07** | If payment succeeds but issuance subsequently fails, the flow shall use a compensating/recovery mechanism so that no **permanently uncompensated** successful payment remains without a corresponding ticket; failures and recoverable intermediate states must not be misreported as completed purchases. | **Must** | `RF-023`, `RNF-008`, `AS-18`; concrete Saga steps remain to be designed. |
| **REQ-TKP-08** | An authenticated passenger shall be able to consult **only tickets owned by that passenger**, including ticket type, current state, remaining journey count where applicable, and available validity information. | **Must** | `RF-024`, `RNF-010`, `AS-19`. |
| **REQ-TKP-09** | Newly issued tickets shall use the team's ticket-state vocabulary (`COMPRADO`, `ATIVO`, `ESGOTADO`, `EXPIRADO`, `CANCELADO`). Issuance shall not itself count as a travel validation or consume a journey. The initial `COMPRADO` state is a proposed mapping (`DEC-TKP-02`) to be checked against the state model. | **Must** | `RF-025`, `RF-026`, `AS-07`, `AS-08`; proposed initial state. |
| **REQ-TKP-10** | Issued ticket records shall preserve the information required to enforce type-specific validity later: single/10-journey limits and pass duration starting with **first accepted validation**, not purchase. This purchase feature shall not perform ticket validation or activate a pass. | **Must** | `RF-018`, `RF-026`, `AS-07`; exact durations and representation remain open. |
| **REQ-TKP-11** | Purchase and ticket records shall be persisted within the Ticketing Service's own database and remain available after application/container restart. The service shall reference the Core passenger identity through an explicit contract, not a cross-service database foreign key. | **Must** | `RNF-014`, `RNF-015`, `AS-01`; `.ai/steering/tech-stack.md`. |
| **REQ-TKP-12** | Failures of unrelated services (notably Notifications) shall not prevent an otherwise valid purchase. Failures of required dependencies shall be handled explicitly, including timeouts and safe recovery, without duplicate issuance or silent success. | **Must** | `RNF-004`, `RNF-006`, `RNF-007`, `AS-17`, `AS-18`. |

---

## 5. Relevant Constraints & Conventions

1. **API contracts and authorization (`.ai/steering/conventions.md`, `principles.md`):**
   - Versioned REST interfaces with plural resource names, declared request/response DTO schemas, and server-side authorization.
   - The current repository's Nginx configuration already routes `/api/v1/ticketing/` to the Ticketing Service. **Proposed**, subject to review, endpoints are `GET /api/v1/ticketing/ticket-types`, `POST /api/v1/ticketing/purchases`, and `GET /api/v1/ticketing/tickets`. These are **not** routes mandated verbatim by the assignment. The shared `conventions.md` uses the generic `/api/v1/{resource}` notation; confirm the service-prefixed exception with the team without introducing parallel routes.
   - Standardized errors: `{ "error": { "code": "...", "message": "..." } }`. Relevant conventions include `400` invalid input, `401` no authentication, `403` insufficient permission, `409` conflict, and `422` business-rule failure; exact error codes for payment outcomes are to be decided.
   - Passenger identity must come from authenticated server-side context; another passenger's tickets must not be exposed.

2. **Database (`.ai/steering/conventions.md`, `tech-stack.md`):**
   - PostgreSQL 16, logical database `ticketing_db`, migrations managed by **Flyway**.
   - Plural `snake_case` table names; `snake_case` columns; each table has `id` (UUID), `created_at`, `updated_at`; do not edit migrations already applied.
   - Persistent uniqueness constraints must participate in idempotency enforcement. Exact keys, transaction boundaries, and table design belong in `design.md`.
   - The Core Service owns user records. Ticketing must not join directly across service databases or presume a database-enforced foreign key to `core_db.users`.
   - **Ticket-state naming to reconcile:** `RF-025`/`AS-08` use `COMPRADO`, `ATIVO`, `ESGOTADO`, `EXPIRADO`, `CANCELADO`, while `.ai/steering/tech-stack.md` lists their English equivalents. This spec preserves the `RF-025` terms; the team must agree one canonical persisted/API representation (or an explicit mapping) before implementing the enum. No additional states are introduced.

3. **Service boundaries and technology (`.ai/steering/tech-stack.md`):**
   - Java 21, Spring Boot 3, Spring Data JPA, Jakarta Validation, Maven; React 19 + TypeScript for passenger UI.
   - A simulated payment gateway is a configured integration boundary. RabbitMQ and the Transactional Outbox are relevant where purchase/recovery operations emit events; do not add unsupported event types solely to increase architectural complexity.
   - No real bank/card provider, no second user authority, and no independently deployed ticketing UI separate from the shared web app.

4. **Reliability, observability, and security (`.ai/steering/principles.md`, `conventions.md`):**
   - Critical writes are idempotent. Multi-write local operations are transactional; cross-boundary operations use explicit compensation rather than distributed 2PC.
   - Timeouts and unknown payment outcomes must not be treated as definitively failed or successful without reconciliation.
   - Propagate `X-Correlation-ID`; use structured logs and do not log secrets, JWTs, payment credentials, or passenger personal data.
   - Preserve historical purchase/ticket information and do not expose it across passenger accounts.

5. **Testability and SDD workflow (PL6/PL7):**
   - Acceptance scenarios must map to real executable tests (JUnit 5/MockMvc, PostgreSQL integration tests, and suitable UI/system tests).
   - Name tests `Method_Scenario_ExpectedResult`, consistently across test code, `tasks.md`, and `validation.md` once test names are finalized in PL7.
   - The feature specification, design, implementation plan, and critical-review decisions will be recorded in sibling `requirements.md`, `design.md`, `tasks.md`, and `review.md` files. Actual commands and test outcomes belong in PL7's `validation.md`.

---

## 6. Verifiable Acceptance Scenarios (Gherkin)

**Test fixture conventions:** UUIDs represent existing users/ticket types; prices and exact validity durations are configured test data, **not values imposed by the assignment**. The API paths below follow the **provisional** contract in Section 5 and require confirmation during PL6 review. Scenarios with a simulator assume that its test outcome can be controlled via an approved test configuration/interface.

### Scenario 1: Successful ticket purchase and issuance — initial PL7 target

```gherkin
Scenario: Authenticated passenger buys one ticket after successful simulated payment
  Given a passenger is authenticated with a valid passenger identity
  And a purchasable ticket type exists with a configured price
  And the simulated payment gateway is configured to approve this payment
  And no purchase exists for this passenger and Idempotency-Key "purchase-001"
  When the passenger sends POST "/api/v1/ticketing/purchases"
    with the selected ticket type and Idempotency-Key "purchase-001"
  Then the API reports a successful ticket purchase
  And exactly one purchase is recorded for that operation
  And exactly one ticket is persisted for that purchase and passenger
  And the ticket references the selected ticket type
  And the ticket is not already validated or consumed
  And the ticket can be retrieved through the passenger's ticket list
```

### Scenario 2: Unauthenticated purchase rejected

```gherkin
Scenario: Unauthenticated visitor cannot purchase a ticket
  Given a purchasable ticket type exists
  And the visitor has no valid authentication credentials
  When the visitor sends POST "/api/v1/ticketing/purchases" for that ticket type
  Then the response status is 401
  And no payment request is initiated for that visitor
  And no purchase or ticket is issued
```

### Scenario 3: Definitively failed simulated payment

```gherkin
Scenario: Rejected payment does not issue a ticket
  Given a passenger is authenticated
  And a purchasable ticket type exists
  And the simulated payment gateway is configured to reject the payment
  When the passenger requests a purchase with a new Idempotency-Key
  Then the API does not report a successful purchase
  And the response follows the documented error contract
  And no usable ticket is issued for this operation
  And no successful payment remains recorded for this operation
```

### Scenario 4: Repeated purchase request does not issue a duplicate ticket

```gherkin
Scenario: Same purchase retried after a lost response
  Given an authenticated passenger successfully purchased one ticket
    with Idempotency-Key "retry-001" and a specific purchase request
  And the response to the first request was not received by the client
  When the passenger retries the same request with Idempotency-Key "retry-001"
  Then the system resolves the retry without creating a second purchase outcome
  And no second ticket is issued
  And the original ticket remains linked to the passenger
```

### Scenario 5: Issuance failure after simulated payment triggers compensation

```gherkin
Scenario: Issuance fails after simulated payment approval
  Given an authenticated passenger starts a purchase
  And the simulated payment is approved
  And ticket issuance is forced to fail in the test environment
  When the purchase workflow processes the issuance failure
  Then the purchase is not reported as completed successfully
  And the configured Saga compensation or recovery process is initiated
  And after recovery completes there is no uncompensated paid-without-ticket outcome
  And no usable ticket exists unless issuance is successfully finalized
```

### Scenario 6: Passenger can consult only their own tickets

```gherkin
Scenario: Ticket list is scoped to the authenticated passenger
  Given passenger A and passenger B each own tickets
  When passenger A sends GET "/api/v1/ticketing/tickets"
  Then the response includes passenger A's tickets
  And it includes each ticket's type, state, remaining journeys where applicable, and validity information
  And it does not expose any ticket owned by passenger B
```

### Scenario 7: Pass validity is not started by purchase

```gherkin
Scenario: Purchasing a daily pass does not start its 24-hour period
  Given a daily pass type exists in the ticket catalogue
  And an authenticated passenger successfully buys that daily pass
  When the purchase and issued ticket are persisted
  Then the ticket is associated with the passenger
  And no first-accepted-validation timestamp is recorded by the purchase flow
  And the 24-hour pass period has not yet started
```

### Scenario 8: Four ticket types are available to the purchase flow

```gherkin
Scenario: Passenger selects from the configured ticket catalogue
  Given the staff-managed catalogue contains the four supported ticket types
  When the purchase flow requests the available ticket types
  Then the result identifies single-journey, 10-journey, daily 24-hour, and monthly tickets
  And each available type has its configured price and purchase-relevant conditions
  And the purchase feature does not modify catalogue prices
```

---

### Scenario 9: Notifications outage does not block a valid purchase

```gherkin
Scenario: Ticket purchase succeeds while Notifications is unavailable
  Given an authenticated passenger selects a configured purchasable ticket type
  And the simulated payment gateway is configured to approve the payment
  And the Notifications Service is temporarily unavailable
  When the passenger submits a new purchase operation
  Then the Ticketing Service can complete the approved purchase independently
  And exactly one ticket is issued and persisted for that operation
  And the purchase does not require a synchronous response from Notifications
```

**Provenance:** `REQ-TKP-12`, `RNF-004`, `AS-17`. The case assumes Core-issued JWT verification can operate using the approved Ticketing security contract; it does not claim all external dependencies are optional.

### Scenario 10: Unknown simulated-payment outcome is not treated as success

```gherkin
Scenario: Payment timeout leaves the purchase safely recoverable
  Given an authenticated passenger submits a new purchase request with an Idempotency-Key
  And a configured ticket type exists
  And the simulated payment gateway produces a timeout with an unknown payment outcome
  When Ticketing handles that ambiguous response
  Then the purchase is not reported as completed successfully
  And no usable ticket is issued solely on the basis of that timeout
  And the purchase operation and its stable payment reference remain available for reconciliation
  And a retry using the same Idempotency-Key does not create a second purchase or ticket
```

**Provenance:** `REQ-TKP-03`, `REQ-TKP-05`, `REQ-TKP-12`, `RF-021`, `RF-022`, `RNF-006`, `RNF-007`. An exact HTTP code or simulator recovery API is **not** asserted while its contract remains open.

### Scenario 11: Issued ticket survives application restart

```gherkin
Scenario: A completed purchase remains available after Ticketing restarts
  Given an authenticated passenger has completed a purchase
  And the purchase and issued ticket are committed to ticketing_db
  When the Ticketing application container is restarted while PostgreSQL persistent data are retained
  Then the purchase and ticket records still exist in ticketing_db
  And the passenger can retrieve the same ticket using the authenticated ticket-list interface
  And the restart does not issue a second ticket or repeat the payment
```

**Provenance:** `REQ-TKP-11`, `RNF-015`; this is a deploy/integration acceptance check rather than a unit test or an assertion about data after deleting PostgreSQL volumes.

---

## 7. Explicit Assumptions and Decisions

**Already adopted in the team baseline (not independently imposed in full detail by the official statement):**

- **[AS-05 / AS-06]** Payment is simulated with configurable failures; four fixed-price ticket types exist and staff manages the catalogue.
- **[AS-07 / AS-08]** The team has specified validity semantics and the five ticket states; the validation feature will later enforce their transitions.
- **[AS-18]** Critical purchase writes use `Idempotency-Key`, and cross-component operations use compensation/Saga rather than 2PC.
- **[AS-19 / AS-23]** Purchases and personal ticket consultation require authentication; refunds and ticket transfers are not part of the agreed MVP.
- **[Team architecture]** Ticketing & Validation is independently deployed, owns `ticketing_db`, and consumes identity from Core.

**Historical code checkpoint (2026-11-20; superseded by current verification below):** Core `JwtTokenProvider` emits signed JWTs with `sub` = user UUID, `role` = `passenger`/`staff` and a default 24-hour expiry; the JWT also carries `ver` for logout revocation. Compose supplies `JWT_SECRET` to Core and Ticketing. Ticketing now implements local JWT verification plus Core `GET /api/v1/auth/me` identity/revocation confirmation; **15 new security tests and 18 regression tests passed locally (33/33 selected)**, using an HTTP test double for the Core boundary. A live Core login/logout-to-Ticketing check is still pending. Core signs with `signWith(signingKey)` rather than forcing HS256. Nginx routes `/api/v1/ticketing/` over HTTP in development. Flyway V1, JPA entities and repositories exist and passed their selected local tests; no actual purchase API or simulated-payment adapter is implemented yet.

**Proposed decisions for team review — not yet confirmed:**

- **[DEC-TKP-01] One ticket per purchase request:** Limit the initial feature to purchasing one ticket type and issuing one ticket per request. Motivation: a bounded, complete PL7 vertical slice without inventing multi-item cart semantics.
- **[DEC-TKP-02] Initial state:** Set a newly issued, unvalidated ticket to `COMPRADO`; later activation/consumption belongs to Ticket Validation. Motivation: existing `AS-08` state vocabulary and the distinction between issuance and use.
- **[DEC-TKP-03] API namespace:** Expose the purchase-related resources beneath the existing Nginx `/api/v1/ticketing/` route, using plural resource names. Motivation: compatibility with the current repository. Confirm the final request/response DTOs in `design.md`.
- **[DEC-TKP-04] Retry response:** Reusing the same `Idempotency-Key` with the same request should resolve to the original operation rather than re-execute it. The exact replay response/status and handling of reuse with different payloads require a documented decision.

---

## 8. Open Questions

**Checkpoint interpretation (2026-11-21):** The questions below preserve the original PL6 provenance. Purchase cardinality, state, DTO/replay policy and simulator architecture still await team approval. Implementation and local execution have since established the purchase API, an in-process simulated gateway and actual Core/Compose login/logout integration; they are not missing implementations. Refer to the current status above and `validation.md` final matrix for observed evidence. Runtime catalogue management and simulator restart-safe recovery remain open concerns.

**Source check (official assignment, pp. 7–9; team `REQ/REQUISITOS.md`, `AS-05`–`AS-08`, `AS-18`–`AS-19`, `AS-23`):** The project already establishes ticket acquisition and account-bound consultation, different ticket conditions, prevention of duplicate issuance, and recovery from communication failures. The team has further adopted four ticket types, simulated payments, idempotency keys, and compensation/Saga. These are **not open requirements questions** and must not be sent back to stakeholders as if unspecified.

**Decisions requiring explicit team confirmation before the relevant implementation:**

1. **[DEC-TKP-01] Purchase cardinality:** Confirm the proposed one-ticket-per-request boundary for this feature. The assignment requires ticket acquisition but does not prescribe checkout/cart cardinality. **Blocks:** finalizing the request/response contract and the selected PL7 scenario.
2. **Payment simulator boundary:** No implemented simulator or existing HTTP endpoint was found in the updated repository snapshot. Agree whether the team will implement an **in-process simulated `PaymentGateway` adapter** or a separate component, and specify approval, rejection, timeout, stable operation identity and recovery/compensation behavior. The project **requires simulation and configurable failures**, but **does not mandate a separate HTTP payment service**. **Blocks:** claiming full integration/recovery coverage; does **not** block defining the Java port, test-first scenarios or an agreed in-process simulator. A mock of an external boundary must be labeled as such.
3. **Authentication verification in Ticketing:** The existing Core issuer already places the passenger UUID in JWT `sub` and the user role in `role`; the shared `JWT_SECRET` is configured for both services in Compose. **Implemented and locally tested under TASK-TKP-05:** Ticketing-side signature/expiry/allowed-HMAC/claims checks, passenger-role enforcement, and Core `GET /api/v1/auth/me` response handling (approach aligned with the Core contributor on 2026-11-20). The 15 new security tests passed within the 33/33 selected-test run, but **actual live Core-issued tokens and logout-to-Ticketing integration have not yet been exercised**. **Blocks:** claiming secured integrated Scenario 1, not defining its tests or persistence.
4. **[DEC-TKP-04] Idempotency response details:** Agree how the same key with the same payload is answered on a retry, how reuse with a different payload is rejected, and the scope/retention needed for the implementation. Preventing duplicate issuance and using `Idempotency-Key` **are already required by the team**. **Blocks:** final API contract for Scenario 4, not the fundamental anti-duplication requirement.

**Details to resolve in `design.md` or a later validation feature, not additional unanswered project requirements:**

- **Saga design:** Purchase intermediate states, compensation steps, and retry/reconciliation policies are engineering choices required to meet the already-defined consistency and failure requirements; specify them before implementing Scenario 5.
- **Purchase-price history:** Decide how to preserve the price actually paid if staff later changes a catalogue price. This is a persistence/design choice; no invoice or receipt workflow is prescribed by the assignment.
- **Ticket validity details:** The team establishes daily-pass validity of 24 hours from first validation and the same start principle for passes. Exact upper limits for single/10-journey tickets and precise monthly-period semantics are **not specified** in the official assignment. Record them as deferred decisions for ticket validation; do not invent fixed durations in the purchase flow.
- **Catalogue visibility and API representation:** Public versus authenticated catalogue browsing, versioned resource paths, DTO fields, and null/remaining-journey representation are contract/design decisions. The team has already required authentication for **purchase and personal ticket consultation**; this does not imply that merely browsing the catalogue must be public or private.

**PL6 review rule:** Obtain a decision for an item only when it blocks the selected acceptance scenario; otherwise document its owner and defer it to the appropriate design or follow-up feature. Never report an unspecified value or an unapproved proposal as a fact supplied by the project statement.


## Current local verification checkpoint — 2026-11-21

Local TKP-15 validation checkpoint complete (2026-11-21): full Ticketing Maven verify **153/153 PASS**, frontend **54/54 Vitest PASS**, post-wording TypeScript/Vite build and ESLint PASS, default real-stack Playwright **4 PASS + 1 opt-in SKIP**, separate Notifications-outage run **1 PASS**, and completed-ticket restart/SQL/browser reread PASS. **TKP-16 CI/CD, team approvals and simulator restart-safe recovery of uncertain payments remain open.** This is not blanket production or all-scenarios live-E2E approval.

`validation.md` final scenario matrix supersedes implementation-status wording in earlier dated checkpoints. All 12 requirements, 11 acceptance scenarios and 16 planned tasks are retained; no new business rules, fares, migration or feature scope were introduced by this documentation synchronization. Java tests use real PostgreSQL with controlled dependencies; live E2E evidence separately exercises Core/Nginx/Ticketing. Compensation/unknown-payment tests passing within one process do not establish durable recovery after simulator restart.
