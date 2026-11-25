# Implementation & Validation Tasks: Ticket Purchase & Issuance

**PR #9 catalogue bootstrap — locally validated 2026-11-23:** Full Maven verify plus Checkstyle/PMD: **156 tests PASS, zero failures/errors/skips, BUILD SUCCESS**. The rebuilt local Ticketing service is healthy; the catalogue API exposes all four V3 types and preserves the older local demo row. Three Playwright API cases passed; after installing the missing Chromium executable, the UI purchase/new-login case passed separately. The Notifications-outage case was intentionally skipped in this run. Shared dev deployment, the new commit's CI and overall PR approval remain pending; the simulator restart limitation is unchanged.

**Feature Name:** Ticket Purchase & Issuance  
**Directory:** `.ai/sdd/specs/ticket-purchase/tasks.md`  
**Branch:** `4-feat-ticket-purchase`  
**SDLC Phase:** PL6 — Part 4: Task Decomposition (Preparation for PL7)  
**Status:** Local TKP-15 validation checkpoint complete (2026-11-21): full Ticketing Maven verify **153/153 PASS**, frontend **54/54 Vitest PASS**, post-wording TypeScript/Vite build and ESLint PASS, default real-stack Playwright **4 PASS + 1 opt-in SKIP**, separate Notifications-outage run **1 PASS**, and completed-ticket restart/SQL/browser reread PASS. **TKP-16 CI/CD, team approvals and simulator restart-safe recovery of uncertain payments remain open.** This is not blanket production or all-scenarios live-E2E approval.
**Specification baseline:** [`requirements.md`](requirements.md), `REQ-TKP-01`–`REQ-TKP-12`, Scenarios 1–11; [`design.md`](design.md), Sections 1–6.

**Authority and scope:** The official course project statement takes precedence over team requirements (`REQ/REQUISITOS.md`) and `.ai/steering/` decisions. The selected **initial PL7 vertical slice is Scenario 1** (authenticated passenger purchases one ticket after an approved *simulated* payment, and the purchase and ticket are durably persisted and retrievable). This is a **proposed** one-ticket-per-request boundary (`DEC-TKP-01`), not an imposed project rule. Additional scenarios in this plan complete the bounded purchase feature, not the entire Ticketing & Validation subsystem.

**Planning and execution notice:** Earlier prepared/pending labels record historical checkpoints. The latest local result is summarized above and in validation.md final TKP-15 matrix. Historical 152 selected Java tests are superseded by 153 tests in the unfiltered verify run. The 54 frontend tests were already observed after the wording correction; build/lint were subsequently confirmed. Completed-ticket restart and Notifications-down checks now passed; unknown-payment recovery across a simulator restart remains a separate unresolved limit.

---

## 1. Task Dependency & Execution Graph

```mermaid
flowchart TD
    subgraph BACKEND["Backend — Ticketing Service (Java 21 / Spring Boot 3)"]
        T02["TASK-TKP-02: Ticketing persistence & test setup"]
        T03["TASK-TKP-03: Flyway SQL migration"]
        T04["TASK-TKP-04: JPA entities & repositories"]
        T05["TASK-TKP-05: Passenger JWT authorization"]
        T06["TASK-TKP-06: DTOs & error contract"]
        T07["TASK-TKP-07: Catalogue read API"]
        T08["TASK-TKP-08: Payment simulator adapter"]
        T09["TASK-TKP-09: Idempotent purchase persistence"]
        T10["TASK-TKP-10: Approved-payment purchase & issuance"]
        T11["TASK-TKP-11: Purchase REST endpoint"]
        T12["TASK-TKP-12: Payment failures & recovery"]
        T13["TASK-TKP-13: My tickets API"]
    end

    subgraph FRONTEND["Frontend — Web Application (React 19 + TypeScript)"]
        T14["TASK-TKP-14: React purchase & tickets UI"]
    end

    subgraph TESTING["Testing & Validation"]
        T01["TASK-TKP-01: PL7 acceptance test baseline"]
        T15["TASK-TKP-15: Acceptance, integration & E2E validation"]
    end

    subgraph DELIVERY["CI/CD & Evidence"]
        T16["TASK-TKP-16: CI integration & evidence"]
    end

    style BACKEND fill:#fffde6,stroke:#cbbf69,stroke-width:1px
    style FRONTEND fill:#fffde6,stroke:#cbbf69,stroke-width:1px
    style TESTING fill:#fffde6,stroke:#cbbf69,stroke-width:1px
    style DELIVERY fill:#fffde6,stroke:#cbbf69,stroke-width:1px

    T02 --> T01
    T02 --> T03 --> T04
    T04 --> T07
    T04 --> T09
    T05 --> T11
    T06 --> T07
    T06 --> T11
    T08 --> T10
    T09 --> T10
    T04 --> T10
    T10 --> T11
    T04 --> T13
    T05 --> T13
    T06 --> T13
    T10 --> T13
    T11 --> T12
    T08 --> T12
    T07 --> T14
    T11 --> T14
    T13 --> T14
    T01 --> T15
    T12 --> T15
    T13 --> T15
    T14 --> T15
    T15 --> T16
```

**Execution principle:** `TASK-TKP-01` provides the PL7 test-first baseline for Scenario 1 **before implementing purchase behavior**. Minimal environment/test configuration (`TASK-TKP-02`) can precede the first runnable tests; a compile/import/setup error does **not** count as an expected behavioral failure. Implement the small Scenario 1 slice first, then expand to failure/recovery scenarios. Tasks shown in parallel may proceed concurrently only if their interfaces have been agreed.

**Approval gates (not silently assumed):**

- **G1:** Feature author provisionally accepts `DEC-TKP-01` one ticket/request, `DEC-TKP-02` initial `COMPRADO` state, and `DEC-TKP-03` paths/DTOs for the test-first implementation **pending explicit team review before PR**. Also reconcile `RF-025` Portuguese states with `tech-stack.md` English labels; do not create two enums/state machines.
- **G2:** The initial ZIP contained **no existing payment simulator/API**. On 2026-11-21 the feature author provisionally chose a replaceable in-process `PaymentGateway` simulator with controlled approve/reject/timeout, operation lookup and reversal, subject to team review before PR. No external HTTP API is mandatory in the official assignment; however `tech-stack.md` describes a simulated external service, and Compose production refers to `payment-simulator` without a base definition. The in-memory adapter is not durable across restarts and does not complete Saga/recovery or deployed integration. Confirm architecture before claiming full integration.
- **G3:** **Integration approach aligned on 2026-11-20 with the Core contributor:** Ticketing first checks the signed JWT locally using the shared secret, then calls Core `GET /api/v1/auth/me` for each protected request. Core verifies the current `tokenVersion` and returns user `id`/`role`. Invalid/revoked token → `401`, valid non-passenger on passenger-only operation → `403`, unavailable Core → `503` (fail closed). **Selected local Maven security tests passed (33/33 total on 2026-11-20); real Core login/logout→Ticketing and deployed service-to-service connectivity remain to be verified.**
- **G4:** Confirm `DEC-TKP-04` retry response, key scope/retention and recovery semantics **before finalizing Scenarios 4–5**.

---

## 2. Detailed Task Specifications

### TASK-TKP-01: Derive and Execute the Initial PL7 Acceptance Test

- **Type:** Validation (Test-first / API + Persistence)
- **Repository Area:** `DEV/services/ticketing/src/test/java/com/metroisjustabus/ticketing/`; `.ai/sdd/specs/ticket-purchase/validation.md`
- **Traceability:** `REQ-TKP-02`, `REQ-TKP-03`, `REQ-TKP-04`, `REQ-TKP-09`, `REQ-TKP-11`; **Scenario 1**; PL7 Parts 1–2.
- **Dependencies:** `TASK-TKP-02` for a runnable PostgreSQL test environment; reviewed PL6 baseline and G1 for exact expectations. **Must precede purchase behavior implementation (`TASK-TKP-09`–`TASK-TKP-11`).**
- **Actionable Description:**
  1. Translate Scenario 1 into a small number of executable JUnit 5/Spring Boot tests against the real Ticketing application boundary and PostgreSQL (Testcontainers), not mocked purchase persistence.
  2. Set up a reproducible authenticated passenger, configured ticket type and **controlled simulated-payment boundary**. A test double is allowed at the external payment boundary, clearly labeled; it is not proof that a real simulator integration works.
  3. Verify the observable API outcome, **one persisted purchase**, **one persisted ticket** with correct passenger/type, no consumption/activation, and retrieval through the passenger's ticket list. Avoid inventing exact prices or expiry periods.
  4. Execute the tests **before** implementing the missing purchase behavior. Record the exact command, working directory and observed result in `validation.md`. Separate genuine assertion failures from a test that cannot compile/start. If the scenario already passes, verify that it exercises real behavior and do not manufacture a failure.
  5. Finalize names following `Method_Scenario_ExpectedResult`, then synchronize identifiers in **test source**, this `tasks.md`, and `validation.md`.
- **Verifiable Completion Condition:** An executable, requirement-linked Scenario 1 test has an **actual initial execution record** and asserts persistent side effects as well as the response. No test result is claimed before execution.
- **Test-first source and initial execution (2026-11-20):** `TicketPurchaseAcceptanceTest.purchase_AuthenticatedPassengerApprovedPayment_IssuesOnePersistedTicket` exercises the provisional `201/COMPLETED/COMPRADO` HTTP contract, then real PostgreSQL `purchases`/`tickets` rows and `GET /tickets`. With a signed Core-shaped JWT test fixture, it **compiled and ran** on PostgreSQL 16 Testcontainers; observed initial **RED: expected HTTP 201, received 404** because the purchase endpoint is missing (`Tests run: 1, Failures: 1, Errors: 0`). It did not yet reach database side-effect assertions. The test is executable, not passing; `TASK-TKP-09`–`13` will implement the missing behavior. See `validation.md`.

---

### TASK-TKP-02: Configure PostgreSQL, Flyway and Test Dependencies in Ticketing

- **Type:** Implementation (Backend infrastructure / database setup)
- **Repository Area:** `DEV/services/ticketing/pom.xml`; `DEV/services/ticketing/src/main/resources/`; `DEV/services/ticketing/src/test/`; existing Docker Compose files.
- **Traceability:** `REQ-TKP-04`, `REQ-TKP-11`; `RNF-014`, `RNF-015`; PL7 test setup.
- **Dependencies:** None; reuse current project configuration rather than creating a second PostgreSQL server.
- **Actionable Description:**
  1. Add necessary Spring Data JPA, PostgreSQL JDBC, Flyway (`flyway-core` and PostgreSQL support), Jakarta Validation and Testcontainers PostgreSQL/test dependencies; keep Java 21/Spring Boot and Maven versions consistent with the repository.
  2. Configure Ticketing to connect **only** to `ticketing_db`, using existing Compose-provided environment variables/secrets. Preserve the existing health endpoint and Docker build.
  3. Configure Flyway migration discovery and `spring.jpa.hibernate.ddl-auto=validate` (or the team-approved equivalent) so schema creation is version controlled rather than implicit.
  4. Make an isolated PostgreSQL/Testcontainers test profile runnable; do not use H2 tests as sole evidence of production PostgreSQL behavior.
  5. Configuration smoke tests (`TicketingPersistenceConfigurationTest`): `database_RealPostgres_ConnectsToTicketingDb`, `flyway_RealPostgres_InitializesMigrationEngine`, `healthEndpoint_RealPostgres_ReturnsOk`; keep names synchronized with `validation.md`.
- **Verifiable Completion Condition:** Ticketing test configuration boots with a real PostgreSQL database and Flyway enabled; application starts with the agreed credentials/configuration and existing health functionality is unaffected. Record actual commands/results during PL7.
- **Implementation and local test status (2026-11-15):** Persistence/test dependencies, datasource properties, test profile, Flyway migration directory, and three `TicketingPersistenceConfigurationTest` smoke tests implemented. Testcontainers version pinned to `1.21.4` in Ticketing's `pom.xml` after the initially inherited version failed against Docker Engine 29.9.3 (client API `1.32`, minimum accepted `1.40`).
- **Observed verification:** `mvn -B "-Dtest=TicketingPersistenceConfigurationTest" test` — **BUILD SUCCESS, 3 tests, 0 failures/errors/skips**; `mvn -B verify` — **BUILD SUCCESS, 4 tests, 0 failures/errors/skips**, executable Spring Boot JAR created. Both commands were executed from `DEV/services/ticketing` on Windows 11 / Java 21 / Maven 3.9.11 with Docker Engine 29.9.3 and real PostgreSQL 16 via Testcontainers. The original `TicketingApplicationTest` also passed. See [`validation.md`](validation.md) for timestamps, test names, failure and repair details.
- **Remaining verification boundary:** Direct application startup with the repository's Docker Compose stack has **not** been observed; Ticketing GitHub Actions CI was green on 2026-11-20, but this does not prove a deployed Compose runtime; at the TASK-TKP-02 checkpoint no business migrations or successful Scenario 1 acceptance behavior was claimed; TASK-TKP-03 V1 migration has now been applied successfully in isolated PostgreSQL tests (2026-11-20). Team review/approval is still pending.

---

### TASK-TKP-03: Create Flyway Migration for the Ticketing Purchase Schema

- **Type:** Implementation (Database / SQL)
- **Repository Area:** `DEV/services/ticketing/src/main/resources/db/migration/`
- **Traceability:** `REQ-TKP-01`, `REQ-TKP-04`, `REQ-TKP-05`, `REQ-TKP-09`, `REQ-TKP-10`, `REQ-TKP-11`; **Scenarios 1, 4, 7, 8**; `design.md` Section 2.1.
- **Dependencies:** `TASK-TKP-02`; **G1** (especially purchase cardinality and initial state).
- **Actionable Description:**
  1. Inspect existing migrations on the **updated branch** before choosing the next version; add a new immutable Flyway migration (e.g. `V1__create_ticketing_purchase_tables.sql` **only if no Ticketing V1 exists**).
  2. Define proposed `ticket_types`, `purchases` and `tickets` in PostgreSQL 16. Use plural `snake_case`, UUID `id`, `created_at`, `updated_at`, required columns, FKs **within `ticketing_db`**, useful indexes and check/uniqueness constraints as justified in `design.md`. Confirm one DB/API ticket-state representation or documented mapping: `RF-025` is in Portuguese whereas `tech-stack.md` uses English.
  3. Include `(passenger_id, idempotency_key)` uniqueness and stable `payment_operation_id` uniqueness on purchases; `tickets.purchase_id UNIQUE` **only if** one ticket per purchase is approved.
  4. Store `passenger_id` as an external Core UUID **without** a cross-database FK. Preserve purchase amount/currency snapshots if approved; keep time-pass first-validation/expiry fields unset on purchase.
  5. Provide deterministic development/test catalogue fixtures for the **four team-defined types** using agreed configuration; do not invent official fare amounts, fixed single-ticket expiry or monthly interpretation.
- **Verifiable Completion Condition:** Migration succeeds on a **fresh PostgreSQL 16 `ticketing_db`**, Flyway history records it, constraints reject relevant duplicate/invalid references, and restarting the service does not reapply or lose the schema. Applied migrations are not edited afterward.
- **Implementation prepared and locally validated (2026-11-20):** `V1__create_ticketing_purchase_tables.sql` defines `ticket_types`, `purchases` and `tickets`, UUID primary keys, internal foreign keys, purchase idempotency/payment-operation uniqueness, `tickets.purchase_id UNIQUE` under the provisional `DEC-TKP-01`, `RF-025` state checks, numeric checks, and indexes. V1 itself seeds no fares or expiry durations. The 2026-11-23 review follow-up adds demo catalogue data in V3; the four deterministic **test-only** fixtures remain in `src/test/resources/db/fixtures/ticket_types.sql`.
- **Executed tests:** `TicketingSchemaMigrationTest` covers first Flyway application/history, rerun without reapplication, all four synthetic catalogue fixtures, rejection of duplicate/invalid type data, idempotency and payment-operation uniqueness, foreign keys, and a single issued ticket per purchase. **Observed local result:** `mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=TicketingSchemaMigrationTest,TicketingPersistenceConfigurationTest" test` — **BUILD SUCCESS**, 10 tests, 0 failures/errors/skips (7 schema + 3 configuration), on Windows 11 with PostgreSQL 16.16 via Testcontainers (2026-11-20 16:50 UTC). Record in `validation.md`. The Scenario 1 purchase acceptance test should remain RED (HTTP 404) until the API is implemented.

---

### TASK-TKP-04: Implement JPA Entities, Repositories and Query Boundaries

- **Type:** Implementation (Java / Persistence)
- **Repository Area:** `DEV/services/ticketing/src/main/java/com/metroisjustabus/ticketing/{purchase,catalogue,ticket}/` (feature-based package layout)
- **Traceability:** `REQ-TKP-01`, `REQ-TKP-04`, `REQ-TKP-05`, `REQ-TKP-08`–`REQ-TKP-11`; **Scenarios 1, 4, 6–8**.
- **Dependencies:** `TASK-TKP-03`.
- **Actionable Description:**
  1. Create JPA persistence entities for catalogue types, purchase operations and issued tickets, aligned with the approved migration; keep persistence types out of REST responses.
  2. Implement repositories for catalogue lookup, purchase lookup by **passenger + idempotency key**, ticket lookup by authenticated passenger, and atomic issue/finalization operations.
  3. Model purchase status separately from ticket state. Keep the five `RF-025` states `COMPRADO`, `ATIVO`, `ESGOTADO`, `EXPIRADO`, `CANCELADO` in the draft; reconcile their English labels in `tech-stack.md` before implementing DB/API enum encoding. Do not invent automatic validation transitions.
  4. Add PostgreSQL integration tests for unique constraints, owner-scoped queries and ticket/purchase relationships, using the agreed test naming convention.
- **Verifiable Completion Condition:** Repository tests against Testcontainers PostgreSQL prove that a purchase and ticket can be written/retrieved, uniqueness is enforced at DB level, and a query for passenger A does not return passenger B's tickets.
- **Implementation and verification (2026-11-20; 18/18 selected tests passed):** Feature packages `catalogue`, `purchase` and `ticket` now contain `TicketType`, `Purchase`, `Ticket`, `TicketState` (RF-025 Portuguese string mapping) and three Spring Data repositories. PostgreSQL V1 remains untouched. Purchase status stays a `String` until G2/G4 payment/recovery states are agreed; `findByIdForUpdate` is only a lock-capable repository operation, not a payment or issuance workflow. No cross-database Core relation or REST DTOs were introduced.
- **Repository test:** `TicketingRepositoryIntegrationTest` (8 methods) exercises catalogue code/availability, purchase lookup scoped by passenger/idempotency key, uniqueness of purchase keys/payment operations, transactional row locking, persisted ticket associations/default `COMPRADO` state, owner-scoped ticket reads, and one-ticket-per-purchase uniqueness. Real Testcontainers PostgreSQL 16 + Flyway, no H2. **These eight repository tests passed locally**; see `validation.md` for the observed 18-test run, initial `CHAR(3)` mapping failure and successful fix.
- **Named test methods (for traceability):** `catalogue_AvailableType_FindsCodeAndPrice`; `purchase_ValidOperation_FindsByPassengerAndIdempotencyKey`; `purchase_SamePassengerAndKey_RejectsDuplicate`; `purchase_SamePaymentOperation_RejectsDuplicate`; `purchase_ExistingOperation_CanBeLockedForUpdate`; `ticket_IssuedTicket_RetainsPurchaseTypeStateAndValidity`; `ticket_OwnerScopedQuery_ExcludesOtherPassengerTickets`; `ticket_DuplicatePurchaseIssue_RejectsSecondTicket`.

---

### TASK-TKP-05: Verify Core-Issued JWTs and Enforce Passenger Authorization

- **Type:** Implementation + Validation (Backend security)
- **Repository Area:** `DEV/services/ticketing/src/main/java/com/metroisjustabus/ticketing/security/`; related tests.
- **Traceability:** `REQ-TKP-02`, `REQ-TKP-08`, `REQ-TKP-12`; **Scenarios 2, 6**; `RNF-009`, `RNF-010`.
- **Dependencies:** **G3**; can be developed alongside DB tasks after JWT contract confirmation.
- **Actionable Description:**
  1. Use the existing Core `JwtTokenProvider.java` contract (`sub` = UUID, `role` = `passenger`/`staff`, expiry default 24 h) and the Compose-provided `JWT_SECRET`; **implement and test** verification of signature, expiry, approved HMAC algorithm and `passenger` role. Core uses `signWith(signingKey)` without fixing HS256. Do not trust decoded-but-unverified claims.
  2. Establish a verified principal/security context; obtain passenger UUID **server-side**, never from untrusted request body/query parameters. Recheck token revocation through Core `GET /api/v1/auth/me` and ensure the Core user ID and role agree with signed JWT claims; never query `core_db` directly.
  3. Enforce `401` for missing, invalid, expired or Core-revoked credentials; `403` for a verified staff token on passenger-only operations; and `503` on Core transport/5xx failures (fail closed). No payment side effect on any denied path.
  4. Reuse existing gateway/security patterns, propagate `X-Correlation-ID`, and ensure no tokens or personal data appear in logs.
- **Verifiable Completion Condition:** Signed JWT/MockMvc and Core HTTP contract tests pass for `401`/`403`/`503`, consistent principal extraction and role checks. **Local status (2026-11-20): 15 new security tests passed** within the 33-test selected run; see `validation.md`. Once purchase/ticket controllers exist, additionally prove owner isolation and zero payment/persistence effects on denied requests; real Core logout→Ticketing revocation integration must be checked before final sign-off. These local tests use a simulated Core HTTP boundary.

---

### TASK-TKP-06: Finalize API DTOs, Input Validation and Consistent Errors

- **Type:** Implementation (Backend API contracts)
- **Repository Area:** `DEV/services/ticketing/src/main/java/com/metroisjustabus/ticketing/{purchase,ticket,catalogue}/api/` and exception-handling package.
- **Traceability:** `REQ-TKP-01`–`REQ-TKP-06`, `REQ-TKP-08`; **Scenarios 1–4, 6, 8**; `design.md` Sections 2.3 and 3.
- **Dependencies:** **G1/G4** for contract details; code can be shaped in parallel with `TASK-TKP-03` after team approval.
- **Actionable Description:**
  1. Review and approve proposed plural paths under the existing `/api/v1/ticketing/` Nginx prefix; align actual controller mappings with proxy rewrites.
  2. Define Java `record` DTOs with Jakarta/Bean Validation for ticket types, purchase requests/responses and ticket summaries; expose no persistence entities.
  3. Require `Idempotency-Key` for purchase writes; reject malformed/missing inputs with the agreed `400` envelope.
  4. Implement/reuse `@RestControllerAdvice` with `{ "error": { "code": "...", "message": "..." } }` and standardized `400`, `401`, `403`, `404`, `409`, `422` **as applicable to agreed cases**, not invented failure categories.
  5. Document the approved replay/pending response and status **before** encoding it as a test assertion.
- **Verifiable Completion Condition:** Contract/MockMvc tests verify payload schemas, status codes, validation errors and absence of sensitive fields; OpenAPI/spec examples, if used, agree with implemented DTOs and `requirements.md`.
- **Implemented and verified locally 2026-11-21 (TASK-TKP-06; 15 contract tests passed in the 48-test selected run):** Added Java record DTOs `CreatePurchaseRequest`, `PurchaseResponse`, `TicketSummaryResponse`, `TicketTypeResponse`; `IdempotencyKeyValidator`; standardized `ApiErrorResponse`, `TicketingApiException` and `TicketingExceptionHandler`. `TicketingApiContractTest` contains **15 isolated MockMvc contract tests** using a test-only probe controller (no production purchase endpoints, payment processing or database writes). It checks valid/missing/invalid inputs, header validation, error envelopes (`400`, `404`, `409`, `422`, `500`), and sensitive-field exclusion. The reusable key validator must be invoked by the actual purchase controller in TASK-TKP-11; passing this probe would not mean that endpoint exists. `DEC-TKP-04` replay/pending semantics remain unresolved and deliberately are not asserted. Developer-provided Maven log confirms `BUILD SUCCESS`, 48/48 selected tests, 0 failures/errors/skips, at 2026-11-21 00:31 UTC. This result does not include the still-RED `TicketPurchaseAcceptanceTest` or prove an actual purchase; see `validation.md`.

---

### TASK-TKP-07: Expose a Read-Only Ticket Catalogue

- **Type:** Implementation + Validation (Backend catalogue)
- **Repository Area:** `DEV/services/ticketing/src/main/java/com/metroisjustabus/ticketing/catalogue/`; tests.
- **Traceability:** `REQ-TKP-01`; **Scenario 8**.
- **Dependencies:** `TASK-TKP-04`, `TASK-TKP-06`; approved catalogue test fixture/configuration.
- **Actionable Description:**
  1. Add a read-only catalogue service and proposed `GET /api/v1/ticketing/ticket-types` route.
  2. Return the **four configured** types and purchase-relevant pricing/conditions from persisted or agreed catalogue configuration, not hard-coded arbitrary example prices.
  3. Keep staff catalogue creation/price edits **outside** this feature; if catalogue management is not available yet, use documented fixtures and identify this as an integration dependency.
  4. Add a controller/repository acceptance test for Scenario 8.
- **Verifiable Completion Condition:** With a controlled four-type catalogue, the endpoint returns correct configured type codes, prices and conditions without modifying catalogue data.
- **Implemented and locally verified 2026-11-21:** Added `catalogue/TicketCatalogueService.java` and `catalogue/api/TicketCatalogueController.java`. `GET /api/v1/ticketing/ticket-types` uses `findByAvailableTrueOrderByCodeAsc()` and the existing `TicketTypeResponse` DTO. No write operation, prices or production data were added; the endpoint returns `[]` when no types are available. After V3 a fresh runtime DB contains four demo types; existing configured types are preserved. The existing security chain permits anonymous GET for this route; public-versus-authenticated catalogue browsing remains subject to team confirmation before PR.
- **Integration tests (six methods in `TicketCatalogueIntegrationTest`):** `catalogue_FourConfiguredTypes_ReturnsOrderedPricesAndConditions`; `catalogue_UnavailableType_ExcludesItFromResults`; `catalogue_UpdatedConfiguredPrice_ReturnsCurrentDatabaseValue`; `catalogue_NoAvailableTypes_ReturnsEmptyArray`; `catalogue_ReadRequest_DoesNotModifyPersistedCatalogue`; `catalogue_AnonymousWriteAttempt_IsRejectedWithoutModification`. The first five use a disposable PostgreSQL 16/Testcontainers DB and test-only fixtures; the last checks that an unauthenticated POST is rejected without modifying data. **Developer-provided Maven log confirms all six tests PASS within 54/54 selected tests, zero failures/errors/skips, `BUILD SUCCESS` at 2026-11-21 00:39 UTC.**

---

### TASK-TKP-08: Implement the Simulated Payment Gateway Boundary

- **Type:** Implementation + Validation (Integration / simulated external dependency)
- **Repository Area:** `DEV/services/ticketing/src/main/java/com/metroisjustabus/ticketing/purchase/payment/`; simulator integration/config; tests.
- **Traceability:** `REQ-TKP-03`, `REQ-TKP-06`, `REQ-TKP-07`, `REQ-TKP-12`; **Scenarios 1, 3, 5**.
- **Dependencies:** **G2** — team selection of the simulator implementation/contract. **Not blocked for port/interface or controlled test-first work**; the current repo has no existing simulator, and a separate HTTP API is not mandatory. Full integration and failure/recovery evidence depend on the agreed implementation.
- **Actionable Description:**
  1. Define the application-facing `PaymentGateway` port with a **stable payment operation ID**, agreed amount/currency and correlation ID.
  2. Implement the **team-approved simulated adapter**, in-process behind this Java port or as a separate component if justified, exposing **approved**, **definitively rejected** and **unknown/timeout** outcomes. Do not integrate a real provider or assume existing HTTP endpoints.
  3. Confirm whether repeated calls with the same operation ID are deduplicated or queryable, and how technical compensation/reconciliation works before enabling those paths.
  4. Write controlled adapter/contract tests; distinguish a mocked boundary from a successful call to the deployed simulator.
- **Verifiable Completion Condition:** The **implemented, configured** simulated adapter (not merely an external-boundary mock) demonstrably handles approved, rejected and timeout outcomes via executable tests; identity/repeat semantics are documented. If the selected implementation is unavailable, mark full integration **Blocked**, not `Pass`.


- **Provisional implementation verified locally 2026-11-21 (69/69 selected tests PASS, 15 new):** `purchase/payment/PaymentGateway`, immutable `PaymentRequest`/`PaymentResult`/`PaymentStatus` types, explicit `PaymentOutcome`/`PaymentState`/`PaymentReversalOutcome` enums and Spring `SimulatedPaymentGateway`. Server-controlled `PAYMENT_SIMULATOR_MODE=APPROVE|REJECT|TIMEOUT_BEFORE_PROCESSING|TIMEOUT_AFTER_APPROVAL`, optional latency; repeated operation IDs with different amount/currency are rejected, successful reversal is idempotent, and timeout-after-approval returns `UNKNOWN` while `lookup` reveals the simulated committed effect. No client-controlled approval headers, real card data or network endpoint. `SimulatedPaymentGatewayTest` contains **15 focused unit/Spring bean tests**; user-provided Maven log confirms **69/69 selected PASS, BUILD SUCCESS**, 2026-11-21 00:54 UTC. This excludes the intentionally RED Scenario 1.
- **Explicit limitation:** The simulator's operation registry is **in-memory**. No durable payment ledger or real external integration exists; restart-safe reconciliation, durable Saga coordination and end-to-end purchase behavior remain pending TKP-09/10/12. Technical reversal is a simulated compensation primitive, not proof that RF-023 has been met. The process-level architecture decision still requires team review before PR.

---

### TASK-TKP-09: Persist and Claim Idempotent Purchase Operations

- **Type:** Implementation + Validation (Java / transactional persistence)
- **Repository Area:** `DEV/services/ticketing/src/main/java/com/metroisjustabus/ticketing/purchase/`; database integration tests.
- **Traceability:** `REQ-TKP-04`, `REQ-TKP-05`, `REQ-TKP-11`; **Scenarios 1, 4**.
- **Dependencies:** `TASK-TKP-04`, `TASK-TKP-06`; **G4** for replay/change-payload response and key scope.
- **Actionable Description:**
  1. Persist or look up a purchase operation scoped by verified `passenger_id` and `Idempotency-Key`; include the request fingerprint.
  2. Reuse the original purchase/operation on same-key/same-payload retry without issuing another ticket or initiating a second payment operation; reject same-key/different-payload according to approved contract.
  3. Handle concurrent same-key requests using DB uniqueness and a bounded claim/lease or other **documented** safe coordination mechanism; retain stable payment operation identity.
  4. Keep the gateway call **outside** long-running DB transactions/locks; avoid holding transactions open while waiting on network requests.
  5. Test sequential and concurrent duplicates, not merely frontend double-click prevention.
- **Verifiable Completion Condition:** PostgreSQL integration tests show **at most one purchase operation/payment identity** per accepted idempotency key and prevent duplicate ticket issuance under concurrent requests; no unapproved replay code/status is asserted.

- **Implementation prepared 2026-11-21; tests not yet executed:** `PurchaseOperationService` performs a short, explicit `REQUIRES_NEW`/`READ_COMMITTED` transaction. First read any existing passenger-scoped operation, then use PostgreSQL `INSERT ... ON CONFLICT (passenger_id, idempotency_key) DO NOTHING` to atomically claim a new `PENDING_PAYMENT` row, with server-side price/currency snapshots, SHA-256 fingerprint of the current request body's `ticketTypeId`, and stable random payment operation ID. The insert winner alone returns `newlyClaimed=true` / `mayInitiatePayment=true`; all retries, including concurrent contenders, read the original row without invoking the payment gateway. Same key with a different fingerprint raises the domain-only `IdempotencyPayloadMismatchException`; **no HTTP replay code, retention period or lease policy has been approved**. Without a lease, a crashed pending claim remains pending for explicit TASK-TKP-12 reconciliation, not a blind payment retry. The new `PurchaseOperationClaimIntegrationTest` contains **12 PostgreSQL integration tests**, including concurrent same-payload, mixed-payload and direct duplicate ticket issuance attempts; tests still require user's Maven run. No V1 change, payment call, purchase controller or ticket-finalization flow in this task.


---

### TASK-TKP-10: Implement Approved-Payment Purchase and Atomic Ticket Issuance

- **Type:** Implementation + Validation (Backend business logic)
- **Repository Area:** `DEV/services/ticketing/src/main/java/com/metroisjustabus/ticketing/purchase/`; ticket persistence; tests.
- **Traceability:** `REQ-TKP-02`–`REQ-TKP-05`, `REQ-TKP-09`–`REQ-TKP-11`; **Scenarios 1, 7**.
- **Dependencies:** `TASK-TKP-04`, `TASK-TKP-08`, `TASK-TKP-09`; **G1/G2**.
- **Actionable Description:**
  1. Implement the proposed one-ticket purchase flow: authorize passenger, find configured type, claim/persist pending operation, request **simulated** payment, and finalize only on confirmed approval.
  2. In **one local `@Transactional` finalization**, mark purchase as completed and insert its issued ticket with the authenticated passenger, selected type and approved initial state (`DEC-TKP-02`).
  3. Never issue a usable ticket for unknown/rejected payment; never use Core's database tables directly.
  4. For a pass, persist `first_validated_at = NULL` and do not start the time window or consume journeys at purchase. Preserve catalogue-defined limits without inventing specific durations.
  5. Run and refine the prewritten **Scenario 1** tests from `TASK-TKP-01`, preserving their reviewed expectations; add an explicit Scenario 7 persistence test.
- **Verifiable Completion Condition:** Approved-payment Scenario 1 passes **against actual Spring Boot code and PostgreSQL**: one completed purchase, exactly one issued ticket, correct authenticated owner/type, stable fields, no activation/consumption, and a ticket query can retrieve it once the query API is in place.

- **Implementation prepared (2026-11-21; Maven pending):** `PurchaseWorkflowService` calls the durable TKP-09 claim, invokes `PaymentGateway.authorize(...)` **only for the first claim** and outside a transaction, and delegates approved outcomes to separate `PurchaseIssuanceService.finalizeApproved(...)` (`@Transactional(REQUIRES_NEW)`, pessimistic purchase-row lock, one ticket per purchase). Purchase status and ticket insertion commit/roll back together; ticket owner/type and full journey quota are taken from persisted purchase/catalogue data. `PurchaseProcessingResult` is **internal**, not the still-open HTTP contract. Rejections, unknown outcomes and gateway failures never issue a ticket; the claim remains pending until TASK-TKP-12 implements durable failure state, recovery and compensation.
- **Prepared tests (14 methods in `PurchaseIssuanceIntegrationTest`):** real PostgreSQL/Testcontainers with mocked only the payment port; single/ten-journey issuance, Scenario 7 daily-pass activation deferred, idempotent replay and changed catalogue, payment rejection/timeout and gateway exception, rollback after forced DB finalization failure, wrong operation ID, concurrent replay/finalization, and payment authorization outside DB transaction. **Additionally, 2 tests in `PurchaseWorkflowSimulatorIntegrationTest` use the real in-process simulator together with PostgreSQL. Developer log (2026-11-21 01:33 UTC) confirms 97/97 selected tests PASS (16 new + 81 previous), zero failures/errors/skips, `BUILD SUCCESS`.** The initial complete Scenario 1 REST acceptance test remains RED until TASK-TKP-13 adds `GET /tickets` (TASK-TKP-11 now prepares `POST /purchases`).

---

### TASK-TKP-11: Expose the Purchase REST Endpoint

- **Type:** Implementation + Validation (Backend API)
- **Repository Area:** `DEV/services/ticketing/src/main/java/com/metroisjustabus/ticketing/purchase/api/`; MockMvc tests; Nginx route checks.
- **Traceability:** `REQ-TKP-02`–`REQ-TKP-06`, `REQ-TKP-09`; **Scenarios 1–4**.
- **Dependencies:** `TASK-TKP-05`, `TASK-TKP-06`, `TASK-TKP-10`.
- **Actionable Description:**
  1. Implement approved `POST /api/v1/ticketing/purchases` controller (`@RestController`, `@Valid`) with server-side verified passenger identity and `Idempotency-Key`.
  2. Map purchase result to contract DTO, including issued ticket reference on completed success. **Do not** report success when payment/issuance status is uncertain.
  3. Apply standard error envelope and documented statuses. Confirm gateway routing preserves authentication and correlation headers.
  4. Add MockMvc tests for authenticated success and unauthorized/invalid requests; ensure no payment side effects on denied access.
- **Verifiable Completion Condition:** HTTP integration tests exercise the real controller/service/persistence flow with required headers and documented statuses; verified `401/403` requests invoke neither payment nor ticket issuance.

- **Prepared implementation (2026-11-21; Maven pending):** Added `purchase/api/PurchaseController` for passenger-only `POST /api/v1/ticketing/purchases` with `@Valid` body, required opaque `Idempotency-Key`, and `@AuthenticationPrincipal TicketingPrincipal` from the existing Core-revalidated security filter. The controller calls TASK-TKP-10 `PurchaseWorkflowService`, reads the persisted price/currency snapshot, and returns only the provisional `PurchaseResponse` DTO (no supplied passenger ID, amount or payment credentials). A narrowly typed `TicketTypeUnavailableException` maps unavailable/newly requested catalogue types to a safe 404 without masking unrelated programming errors. Existing `IdempotencyPayloadMismatchException` maps to 409. Definitive immediate payment rejection maps to 422; unknown or pending (including duplicate in-flight claims) maps to 202 without implying ticket issuance; new completed purchase maps to 201, completed replay to 200. All these statuses remain **provisional `DEC-TKP-03/04` until the team approves the API contract**. Rejected/ambiguous durable recovery and a final non-pending refusal state remain TASK-TKP-12, so a rejected first attempt can leave a pending operation for later reconciliation. No Nginx changes were needed: existing `/api/v1/ticketing/` routing preserves request headers by default and already sets/forwards `X-Correlation-ID`.
- **Prepared tests, NOT yet Maven-tested:** `TicketPurchaseEndpointIntegrationTest` (19 methods) exercises the real MVC + JWT/Core test double + PostgreSQL + payment port mock: 201/200/202/409/422/400/404, identity isolation, body/header validation, revoked/core-down/role-denied/no-token paths without payment or purchase writes, gateway exceptions, correlation header. `TicketPurchaseHttpSimulatorIntegrationTest` (1 method) exercises real MVC + real in-process simulator + PostgreSQL, with only Core auth stubbed; new purchase 201, replay 200, single stored ticket. **20 new test methods, expected 117 selected including the previously validated 97**, excluding `TicketPurchaseAcceptanceTest` until TASK-TKP-13 implements GET owned tickets. Real Nginx reverse proxy and live Core tokens/logout are not yet exercised.

---

### TASK-TKP-12: Implement Rejection, Timeouts, Compensation and Safe Recovery

- **Type:** Implementation + Validation (Backend resilience / Saga)
- **Repository Area:** `DEV/services/ticketing/src/main/java/com/metroisjustabus/ticketing/purchase/`; simulator adapter and tests.
- **Traceability:** `REQ-TKP-03`, `REQ-TKP-05`–`REQ-TKP-07`, `REQ-TKP-12`; **Scenarios 3–5, 9–10**.
- **Dependencies:** `TASK-TKP-08`, `TASK-TKP-09`, `TASK-TKP-10`, `TASK-TKP-11`; **G2/G4, approved recovery capabilities**.
- **Actionable Description:**
  1. On confirmed payment refusal, record a non-success purchase outcome and issue **no** usable ticket; return the agreed error contract (Scenario 3).
  2. On timeout/ambiguous payment, keep an explicitly recoverable state; query/reconcile using the stable operation reference before reissuing any request with financial effect.
  3. If a payment was approved but ticket finalization fails, arrange **technical compensation or safe finalization/reconciliation** (Saga). Do not claim instant reversal or call an API that does not exist.
  4. Implement bounded retries with durable state and observability; ensure duplicate client requests/worker retries never create a second ticket.
  5. Write failure-injection tests for refusal, timeout, issuance failure, recovery, concurrent retries, and failure isolation from Notifications (Scenario 9), and unknown-payment recovery (Scenario 10).
- **Verifiable Completion Condition:** Controlled integration tests demonstrate no ticket on refused payment, no duplicate payment/ticket on uncertain retry, and eventual **verified** consistent outcomes after induced issuance failure; unresolved simulator capability stays **Blocked**, not falsely passing.

- **TASK-TKP-12 source prepared (2026-11-21; Maven pending):** `PurchaseRecoveryService` records terminal `REJECTED`, ambiguous `PAYMENT_UNKNOWN`, confirmed `PAYMENT_APPROVED`, compensation-in-flight `COMPENSATING`, unresolved `COMPENSATION_PENDING`, and verified `COMPENSATED`, while TKP-10 continues to own the transactional `COMPLETED` + ticket transition. PostgreSQL Flyway **V2** adds durable `recovery_attempts`, `recovery_lease_token`, `recovery_lease_until`; V1 remains immutable. Recovery checks the same stable payment operation using `lookup()`, never invokes a second `authorize()`, and coordinates duplicate workers through a short DB lease with a provisional limit of 3 attempts. `reverse()` is invoked **only after confirmed payment approval plus failed issuance**; `NOT_FOUND`, `NOT_REVERSIBLE`, exceptions or unknown results do not prove reversal. HTTP refusal/replay remains a 422 (provisional); timeout/reconciliation-pending remains 202. The optional background worker is disabled by default (`PURCHASE_RECOVERY_SCHEDULER_ENABLED=false`) until the team reviews the simulator's restart behavior; `reconcile(UUID)` and `reconcileDue(...)` provide explicit/test triggers. New tests: 14 PostgreSQL recovery/Saga methods, 3 PostgreSQL tests using the real simulator modes, 2 updated HTTP tests, 1 Flyway V2 test (**20 new**, expected selected total **137**, **not yet executed**). Updated existing TKP-10/11 assertions to reflect persisted statuses without removing the transaction rollback test.
- **Unresolved/blocked:** The in-memory payment adapter forgets operations after restart; a `NOT_FOUND` lookup must remain unknown, and manual/operator intervention is needed after the bounded retry budget. No guaranteed cross-restart recovery or completed deployed Saga is claimed. Notifications outage is structurally independent of Ticketing's purchase method; the live service-down scenario is still pending. G2 and G4 require team review before PR.


---

### TASK-TKP-13: Expose Passenger-Scoped Ticket Listing

- **Type:** Implementation + Validation (Backend query API)
- **Repository Area:** `DEV/services/ticketing/src/main/java/com/metroisjustabus/ticketing/ticket/`; tests.
- **Traceability:** `REQ-TKP-08`, `REQ-TKP-09`, `REQ-TKP-10`; **Scenarios 1, 6, 7**.
- **Dependencies:** `TASK-TKP-04`, `TASK-TKP-05`, `TASK-TKP-06`, `TASK-TKP-10` for end-to-end issued-ticket retrieval.
- **Actionable Description:**
  1. Implement approved `GET /api/v1/ticketing/tickets` returning DTOs scoped to **verified JWT `sub`**, including type, state, remaining journeys where applicable and available validity data.
  2. Expose `null` or documented absence for time-pass activation/expiry values not yet determined; never fabricate first validation time on purchase.
  3. Ensure unauthorized visitors cannot query tickets and client-provided alternative passenger IDs do not bypass repository-level filtering.
  4. Add PostgreSQL-backed two-passenger integration test and ticket-list controller test.
- **Verifiable Completion Condition:** Scenario 6 passes with real persistence: passenger A sees A's tickets and never B's, including through modified request parameters; Scenario 1's issued ticket appears in its owner's listing.

**Implementation prepared (2026-11-21; awaiting developer Maven):** `PassengerTicketQueryService` provides a read-only, owner-scoped JPA query (`@EntityGraph` for ticket type); `PassengerTicketsController` exposes protected `GET /api/v1/ticketing/tickets` using only the Core-verified `TicketingPrincipal.userId()`, returning the existing `TicketSummaryResponse` list with `Cache-Control: no-store`. No client owner parameter, extra route, new response DTO, Flyway migration, activation or notification behavior was added. `PassengerTicketsIntegrationTest` adds 14 real PostgreSQL/MockMvc/JWT/Core-boundary methods, and the historical test-first `TicketPurchaseAcceptanceTest` has its simulator property aligned to the already implemented `APPROVE` mode for a genuine re-run. These 15 tests are **NOT YET RUN**; the verified prior baseline is 137/137. `DEC-TKP-03` route/DTO approval and live Core/Compose checks remain pending.

---

### TASK-TKP-14: Implement Passenger Catalogue, Checkout and My Tickets UI

- **Type:** Implementation + Validation (Frontend React)
- **Repository Area:** `DEV/frontend/src/features/ticketing/`; `DEV/frontend/src/pages/`; associated Vitest tests.
- **Traceability:** `REQ-TKP-01`–`REQ-TKP-06`, `REQ-TKP-08`–`REQ-TKP-10`; **Scenarios 1–4, 6–8**.
- **Dependencies:** `TASK-TKP-07`, `TASK-TKP-11`, `TASK-TKP-13`; agreed API DTOs.
- **Actionable Description:**
  1. Reuse the **existing shared React SPA and auth store**; do not create a new Ticketing frontend or duplicate server data in Zustand.
  2. Build catalogue read, ticket selection/checkout, pending/failure feedback, and My Tickets displays using existing Tailwind/shadcn components.
  3. Use TanStack Query hooks (`useQuery`/`useMutation`), Zod for API payloads, the agreed error envelope and toasts; preserve an `Idempotency-Key` when retrying **the same** intended operation, rather than generating a new key for every HTTP retry.
  4. Use named exports and team file naming conventions; protect routes appropriately without relying on client-side checks as the security boundary.
  5. Write Vitest/Testing Library tests for catalogue, successful purchase, failed payment feedback, retry behavior and owner ticket list rendering.
- **Verifiable Completion Condition:** Frontend unit/component tests pass using the established toolchain; against a running dev stack a passenger can purchase via the shared UI and see the issued ticket. UI-only/mocked tests do **not** prove persisted issuance.
- **TASK-TKP-14 implementation prepared (2026-11-21, not yet npm-verified):** Reused the shared React Router, Zustand auth store, TanStack Query and existing `Button`/`Alert` visual components. Added `TicketCatalogue`, `TicketCheckout`, `MyTickets` pages and `features/ticketing/` with Zod API DTO validation, React Query hooks, server-error-envelope parsing, owner-only My Tickets, passenger route guard, a small Alert-based dismissible toast and per-intent sessionStorage `Idempotency-Key` reuse. Updated **only** `App.tsx` (three routes plus guard import) and `Navbar.tsx` (ticket catalogue and passenger My Tickets links) among the existing frontend sources. Preserved all existing routes/styles, no new npm dependencies or backend/DB changes. Tests prepared: **7 API contract tests + 10 React Testing Library component tests (17 new)**; previous frontend tests and live browser flow still need local execution. Static TypeScript/TSX parser accepted the 16 touched/created frontend source and test files; **this is not a TypeScript build, Vitest success or `npm run lint`**. The app may show no ticket types in a fresh dev DB until a real staff-approved catalogue is populated. Client-side guard is UX only; backend JWT/Core checks remain mandatory. `DEC-TKP-03/04` provisional; Core/Nginx/Compose integration remains TASK-TKP-15.

- **Latest observed TKP-14 validation update (2026-11-21; supersedes the prepared-only checkpoint above):** Frontend **54/54 Vitest tests PASS across 11 files** (17 initial new Ticketing tests, 3 additional wording tests, and 34 existing regressions). TypeScript/Vite build and ESLint passed **before** the final validity-label correction; later Docker/browser screenshots show the corrected catalogue wording, but no new post-correction local build/lint terminal output was supplied. Live Docker Compose **8/8 services healthy**; Core-authenticated browser session, catalogue data from local PostgreSQL, simulated approved purchase, issuance and My Tickets read succeeded. `psql` confirmed the matching ticket UUID with `COMPRADO`, one journey remaining and purchase `COMPLETED`. The developer also confirmed the same ticket remains visible after logout/login. **Not verified:** payment timeout/failure/reconciliation full-stack scenarios, persistence after container restart, full `mvn verify` or CI, and provisional team decisions. Local demo fare/account are not committed. Detailed evidence and limitations are in `validation.md`.


---

### TASK-TKP-15: Complete Scenario-Based Integration and End-to-End Validation

- **Type:** Validation (Unit / PostgreSQL integration / system E2E)
- **Repository Area:** `DEV/services/ticketing/src/test/`; `DEV/frontend/src/features/ticketing/**/__tests__/`; `DEV/frontend/e2e/`; `.ai/sdd/specs/ticket-purchase/validation.md`.
- **Traceability:** **Scenarios 1–11**; `REQ-TKP-01`–`REQ-TKP-12`; PL7 Parts 3–5.
- **Dependencies:** `TASK-TKP-01`, `TASK-TKP-07`, `TASK-TKP-11`–`TASK-TKP-14`; resolved simulator/recovery gates for failure scenarios.
- **Actionable Description:**
  1. Complete acceptance coverage for **each** Gherkin Scenarios 1–11 in `requirements.md`, with tests mapped to IDs. Include meaningful **failure/recovery** coverage, not merely `/health` or mocked business logic.
  2. Use JUnit 5/MockMvc + **Testcontainers PostgreSQL** for real state assertions; use Vitest/Testing Library for UI, Playwright or REST-level full-stack tests for deployed behavior.
  3. Test duplicate requests under concurrency, rejected/unknown payment, issuance failure and recovery, auth/ownership boundaries, unchanged pass activation, catalogue types, Notifications-down isolation (Scenario 9), and persistence across Ticketing restart (Scenario 11) where applicable.
  4. Verify failure causes before corrections; never weaken accepted assertions merely to obtain green checks. Run regression checks after changes.
  5. In `validation.md` record exact commands, directory/prerequisites, initial failing baseline (or justified absence), final outputs, failures and blocked cases, traceability, human review, AI interventions and limits. Use exact synchronized `Method_Scenario_ExpectedResult` method names finalized in PL7.
  6. Verify Scenario 11 with a Ticketing application-container restart while PostgreSQL persistent data remain intact; confirm original ticket retrieval and no replayed payment.
- **Verifiable Completion Condition:** The selected **complete Scenario 1** has passing executable tests of production behavior and persistence, human-reviewed implementation and reproducible evidence; broader scenarios are marked individually **Pass / Fail / Blocked / Not run** based on reality, not assumed complete.
- **Historical harness preparation (superseded by local results below):** The earlier 152/152 selected Java tests, 54/54 Vitest tests and manually observed full-stack purchase/SQL/logout-login remain historical PASS evidence. Added five real-Compose Playwright cases (four default, one explicitly opt-in Notifications-down) in `DEV/frontend/e2e/ticket-purchase.spec.ts`, plus a per-scenario 1–11 mapping, commands and a read-only PostgreSQL/Ticketing restart check in `validation.md`. The new Playwright tests and outage/restart steps have **not yet been executed**; no production backend, DB, Nginx, Compose, shared CI or existing teammate tests were changed. Simulator state is process-local and creates a documented G2 restart-reconciliation limit.

- **Current local validation checkpoint — COMPLETE with documented limits:** Full Maven verify 153/153, Vitest 54/54, post-correction build/lint, four default full-stack Playwright cases, separate real Notifications outage, restored healthy Notifications, and completed-ticket SQL/UI reread after Ticketing restart all passed. Final per-scenario evidence and exact identifiers are in `validation.md`. No source changes were needed to pass this increment; temporary Node 22 fixed the installer/runtime obstacle. Java failure/recovery cases were exercised with PostgreSQL and controlled gateway boundaries; live fault injection and restart-safe uncertain-payment recovery are not certified. Team approval and actual CI/CD remain outside this local checkpoint, under review/TKP-16.

---

### TASK-TKP-16: Integrate Ticket Purchase into CI/CD and Record Reviewable Evidence

- **Type:** Implementation + Validation (CI / delivery / evidence)
- **Repository Area:** Existing `.github/workflows/ci.yml`, `.github/workflows/cd-dev.yml`, Docker/Compose configuration, feature documentation. Changes to shared files require coordination with the CI/CD owner.
- **Traceability:** `REQ-TKP-11`, `REQ-TKP-12`; **Scenario 1** and applicable scenarios; project requirements for testing, containerization and CI/CDE/CD.
- **Dependencies:** `TASK-TKP-15` for finished acceptance evidence, plus existing shared pipeline/runtime.
- **Actionable Description:**
  1. Ensure the Ticketing Maven build, quality checks and automated tests are actually executed as required in CI; do not hide test failures behind permissive commands or a green gate with skipped tests.
  2. Confirm the Ticketing Docker image is versioned and can be deployed to dev with matching image/tag or other **documented, traceable** artifact promotion; do not claim CI-tested artifact deployment if CD rebuilds a different image locally.
  3. Run end-to-end/system checks on the deployed dev version, including Scenario 1's observable API + persisted ticket, as available to the group.
  4. Preserve deployment/test logs and link the corresponding commit, image, job and evidence in `validation.md` / final team report.
  5. Keep the work limited to this feature; coordinate any shared workflow changes to avoid interfering with the imminent Checkpoint 2.
- **Verifiable Completion Condition:** A real pipeline execution (not just committed YAML) supplies a green, non-skipped Ticketing build/test/quality result and a traceable deployable version; deployed acceptance evidence is reproducible or explicitly marked **Blocked / Not run**.

---

## 3. Explicitly Deferred, Conditional or Blocked Work

| Item / gate | Status and decision owner | Why it matters / allowed work meanwhile |
|---|---|---|
| **`DEC-TKP-01` one ticket/request** | **Feature-author provisional go-ahead 2026-11-20; team review before PR** (G1) | Affects purchase DTO/cardinality and `tickets.purchase_id UNIQUE`. Can prepare documentation and tests, but not approve this silently. |
| **`DEC-TKP-02` initial `COMPRADO` and `DEC-TKP-03` routes/DTOs** | **Feature-author provisional go-ahead 2026-11-20; team review before PR** (G1) | Needed to freeze Scenario 1 API and state assertions. Reconcile Portuguese `RF-025` vs. English `tech-stack.md` state labels; the existing Nginx `/api/v1/ticketing/` route is confirmed, but DTO/resource contracts remain proposals. |
| **Payment simulator boundary** | **Team implementation choice required** (G2) | No simulator exists in the snapshot. Define a `PaymentGateway` port now; choose and implement an in-process adapter or separate simulator before counting integrated Scenario 1/failure tests. A missing external HTTP service is **not** an intrinsic blocker. |
| **Ticketing JWT verification contract** | **Core `/auth/me` approach aligned with Core contributor; 33/33 selected tests passed locally, real service integration pending** (G3) | Local JJWT HMAC/exp/claims verification plus Core `/api/v1/auth/me` check per protected request; Core validates `tokenVersion`. HTTP 401/403/503 and identity mismatch handled without cross-DB queries. Real Core sign/login/logout integration not yet tested. |
| **`DEC-TKP-04` idempotency replay, retention, key scoping** | **Team review required** (G4) | Needed to finalize Scenario 4 and concurrent retry handling; no duplicate issuance is already mandatory. |
| **Saga compensation / reconciliation** | **Conditional on confirmed simulator capabilities** | If payment outcome/reversal cannot be determined safely, Scenario 5 remains blocked pending a real recovery contract; not solved by ignoring errors. |
| **Catalogue administration, validation, occupancy, Notifications UI** | **Out of this feature** | Separate features own these capabilities; do not silently implement them under Ticket Purchase. Scenario 8 reads persisted catalogue rows. V3 now provides four demo types for local/test/dev reproducibility following PR #9 review; the existing fixtures stay isolated in test databases. This does not implement catalogue administration or establish official fares. Public GET/DTO decisions remain reviewable. |
| **New `purchase.*` events / outbox** | **Deferred unless a consumer/event contract is approved** | Do not introduce RabbitMQ integration only to make the diagram more distributed; when required, use a local transactional outbox and documented event schema. |
| **Exact fare prices, single/10-journey expiry and monthly-pass interpretation** | **Not imposed by assignment** | Use team-approved catalogue data/policy or mark as open for the later validation feature; never fabricate business rules. |
| **Production deployment / refund-to-passenger UI / transfer flow** | **Outside this bounded PL7 slice** | Production and cross-service behavior remain group-level final-delivery concerns; technical compensation is still in scope for purchase recovery. |

**PL6 → PL7 transition gate:** `review.md` must record at least **two genuine findings**, decisions (accept/reject/defer), a requirements-to-design-to-tasks-to-acceptance traceability matrix, and the three-scenario testability challenge. Do not invent findings or claim human approvals that have not happened. Begin PL7 implementation only after the **selected Scenario 1** is testable and its blocking G1–G3 decisions are clarified.

**No spec drift:** When PL7 generates definitive test method names, immediately update the corresponding `TASK-TKP-*` descriptions here and the exact identifiers in `validation.md`. A requirement/scenario ID points to an artifact; it does not automatically supply the artifact's contents.


**TASK-TKP-15 observed update (2026-11-21):** Developer screenshot confirms the default full-stack Playwright suite **4 PASS / 1 intentionally skipped / 0 FAIL (6.5s)**, executed using temporary Node 22 with the existing local Playwright CLI. UI purchase and new-login reread, anonymous API rejection, live replay/concurrency and two-passenger isolation passed. Notifications outage and Ticketing process restart remain pending; TKP-15 and TKP-16 are not blanket-complete. See latest validation entry.


**TASK-TKP-15 Scenario 9 update (2026-11-21):** User screenshot confirms the actual Notifications outage case **1 PASS (4.9s)**. Notifications restart executed; final healthy check pending (`health: starting` at two seconds). Ticketing restart Scenario 11 remains pending.


**TASK-TKP-15 Scenario 11 update (2026-11-21):** Developer SQL before/after Ticketing restart confirms the identical ticket `84a218d9-e722-4f3b-83c6-ae0ea386e8c1`, same purchase, COMPRADO/COMPLETED and exactly one ticket per purchase. Ticketing healthy at 16 seconds; browser My Tickets shows that ticket. Local committed-ticket durability check PASS; pending final full Maven verify and frontend post-correction build/lint evidence, without claiming simulator cross-restart unknown-payment recovery.


**TASK-TKP-15 full Maven verification update (2026-11-21 15:57 UTC):** Real developer log confirms unfiltered `mvn -f DEV/services/ticketing/pom.xml -B verify`: **153 PASS / 0 FAIL / 0 ERROR / 0 SKIP**, BUILD SUCCESS, 01:09 min. This includes existing one-test TicketingApplicationTest in addition to previous selected 152. Pending post-wording frontend build/lint; no CI or new static-analysis result implied.


**Final TKP-15 handoff (2026-11-21):** Local validation checkpoint COMPLETE with the explicit limits above: 153 full Maven tests, 54 historical post-wording frontend tests, final build/lint, 4 default Playwright tests, 1 separately executed outage test and completed-ticket restart persistence all passed. Historical pending labels in this file are superseded by this final entry. TKP-16 and outstanding team/reliability gates remain OPEN. The fifth commit should include the new E2E file and these six synchronized feature documents only; no CI/shared-source changes are part of this increment.


## PR #9 review follow-up — Reproducible catalogue data (2026-11-23)

- **Purpose:** Bootstrap a reproducible catalogue for local testing and dev startup.
- **Bounded implementation:** Add `V3__seed_ticket_catalogue.sql` only; V1/V2 and all application Java/React behavior stay unchanged. Bootstrap the four existing type codes with explicit demo names and illustrative EUR amounts, preserving any already configured code with `ON CONFLICT (code) DO NOTHING`. No users, purchases, issued tickets or expiry rules are generated.
- **Affected fixtures:** Clear the disposable fixture DB before loading fixed test rows; add the same SQL isolation to `TicketingRepositoryIntegrationTest.catalogue_AvailableType_FindsCodeAndPrice` inside its existing rollback transaction. The purchase acceptance test already accepts configured catalogue data and stays unchanged. All existing assertions and test names are preserved.
- **New executable identifiers:** `TicketCatalogueSeedMigrationTest.migration_FreshDatabase_SeedsFourAvailableDemoTypesWithoutPurchases`; `TicketCatalogueSeedMigrationTest.migration_ExistingV2Catalogue_PreservesConfiguredTypeAndPurchase`; `TicketCatalogueSeedMigrationTest.migration_Rerun_DoesNotDuplicateTypesOrResetEditedPrice`.
- **Validation:** Full local Maven verify plus Checkstyle/PMD completed with **156/156 tests PASS, zero failures/errors/skips, BUILD SUCCESS** on 2026-11-23. The local rebuilt service is healthy; the API exposes the four V3 types plus the preserved local demo row. Three Playwright API cases and a separately rerun UI purchase/new-login case passed; the optional Notifications outage was not rerun. Shared dev/new-commit CI remain pending. See `validation.md`.
- **Delivery:** Deploy an image built from the updated branch/commit. Flyway applies V3 to an existing V2 DB without deleting volumes or editing migration history. Merely pushing the PR does not update the dev DB. TKP-16 dev deployment and review remain separate evidence gates.
