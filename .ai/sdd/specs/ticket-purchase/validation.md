# Validation — Ticket Purchase & Issuance

**PR #9 catalogue bootstrap — locally validated 2026-11-23:** Full Maven verify plus Checkstyle/PMD: **156 tests PASS, zero failures/errors/skips, BUILD SUCCESS**. The rebuilt local Ticketing service is healthy; the catalogue API exposes all four V3 types and preserves the older local demo row. Three Playwright API cases passed; after installing the missing Chromium executable, the UI purchase/new-login case passed separately. The Notifications-outage case was intentionally skipped in this run. Shared dev deployment, the new commit's CI and overall PR approval remain pending; the simulator restart limitation is unchanged.

**Branch:** `4-feat-ticket-purchase`
**Phase:** PL7
**Historical verification before V3 (2026-11-21):** Full local `mvn -f DEV/services/ticketing/pom.xml -B verify`: **153 tests, zero failures/errors/skips, BUILD SUCCESS**, 01:09 min, finished 15:57:54 UTC (Java 21.0.9/PostgreSQL 16.16/Testcontainers/Flyway V1+V2). Historical frontend Vitest **54/54 PASS**; final post-wording TypeScript/Vite build **PASS** (127 modules, 3.11s) and ESLint **PASS** (no diagnostics). Developer Windows PowerShell evidence, not agent-run or CI-run results.
**Full-stack local verification (2026-11-21): PASS.** Default Playwright suite **4 passed / 1 intentionally skipped / 0 failed (6.5s)**; separate Notifications-down case **1 passed / 0 skipped / 0 failed (4.9s)** and Notifications subsequently restored healthy. Ticketing application restart retained the same committed ticket and purchase with COMPRADO/COMPLETED and one ticket per purchase; authenticated My Tickets reread observed. Tests used real Nginx/Core/Ticketing/PostgreSQL and the configured in-process payment simulator with local demo fare data. The payment itself is simulated as required.
**Scope:** Chronological local evidence with the final scenario matrix below as current status. Earlier prepared/pending entries remain historical and are superseded by later observations. Java integration tests use real PostgreSQL with a controlled/mocked Core boundary; separate Playwright checks exercise real Core. The local TKP-15 validation checkpoint is complete with disclosed coverage limits. Actual CI/CD (TKP-16), team design approvals and simulator restart-safe reconciliation of uncertain payments are not approved or proven by this checkpoint.

## Scope and traceability

The configuration work provides Ticketing's PostgreSQL 16 datasource, Flyway/JPA wiring, an isolated Testcontainers test profile, and regression coverage for the existing health endpoint. Three test methods exercise an actual PostgreSQL container rather than H2; they do **not** test ticket purchase or issuance.

| Requirement / scenario | Task | Code location | Test identifier | Observed local result |
|---|---|---|---|---|
| `REQ-TKP-11`; PostgreSQL configuration prerequisite | `TASK-TKP-02` | `DEV/services/ticketing/src/test/java/com/metroisjustabus/ticketing/TicketingPersistenceConfigurationTest.java` | `database_RealPostgres_ConnectsToTicketingDb` | **PASS** — `ticketing_db` / PostgreSQL connection confirmed |
| `REQ-TKP-11`; Flyway startup | `TASK-TKP-02` | Same test class | `flyway_RealPostgres_InitializesMigrationEngine` | **PASS** — Flyway initialized (at the 2026-11-15 checkpoint, before V1 existed) |
| `REQ-TKP-11`; health regression | `TASK-TKP-02` | Same test class | `healthEndpoint_RealPostgres_ReturnsOk` | **PASS** — existing endpoint checked via MockMvc |
| Existing Ticketing context test (regression) | `TASK-TKP-02` full-suite verification | `DEV/services/ticketing/src/test/java/com/metroisjustabus/ticketing/TicketingApplicationTest.java` | `TicketingApplicationTest` | **PASS** — 1 test (included in `mvn verify`) |

## Local execution environment

- **Date:** 2026-11-15; execution recorded in user-provided Maven terminal logs (times in UTC, as displayed by Maven).
- **Host:** Windows 11, Java 21.0.9 (Temurin), Apache Maven 3.9.11.
- **Docker:** Docker Desktop / Linux engine 29.9.3, context `desktop-linux`, WSL 2, x86_64.
- **Ticketing:** Spring Boot 3.3.5; Testcontainers `1.21.4` (explicit version override in Ticketing's `pom.xml` following the initial compatibility failure).
- **Database:** Disposable `postgres:16-alpine` Testcontainers image; server reported PostgreSQL **16.16**; database name `ticketing_db`. Testcontainers starts and cleans up its own containers; this test does **not** use the long-lived database from Docker Compose.
- **Working directory for commands:** `DEV/services/ticketing`.

## Commands and observed results

### Initial run: environment compatibility failure (17:27 UTC)

```powershell
mvn -B "-Dtest=TicketingPersistenceConfigurationTest" test
```

- Maven located `pom.xml` and compiled Ticketing and the test sources successfully.
- **BUILD FAILURE** occurred during Testcontainers setup, before any test methods ran, when fetching `testcontainers/ryuk:0.7.0`.
- Docker rejected a request made through an older client API: `client version 1.32 is too old. Minimum supported API version is 1.40`.
- **Classification:** Tooling/environment compatibility issue; **not** a behavioral test-first failure for Ticket Purchase and **not** evidence of a database or application defect.
- **Resolution:** Added `<testcontainers.version>1.21.4</testcontainers.version>` in the **Ticketing service's** Maven `<properties>`; this changes its test dependency resolution, not the other services' POM files. Linux/CI compatibility still needs to be observed.

### Focused configuration/integration tests: passed (17:36 UTC)

```powershell
mvn -B "-Dtest=TicketingPersistenceConfigurationTest" test
```

**Actual Maven output:** `Tests run: 3, Failures: 0, Errors: 0, Skipped: 0`; **`BUILD SUCCESS`**; total time **37.732 s** (completed 2026-11-15 17:36:23 UTC).

Evidence from startup logs:
- Docker Engine 29.9.3 was reached by Testcontainers `1.21.4`.
- `testcontainers/ryuk:0.12.0` and `postgres:16-alpine` containers were created and started.
- A real PostgreSQL database `ticketing_db` was reached through a dynamically mapped local port (`57566` in this run); Spring's Hikari connection pool started.
- Flyway connected to PostgreSQL 16.16, created `flyway_schema_history`, and reported **0 migrations** (expected before `TASK-TKP-03`).
- JPA's `EntityManagerFactory` and the Spring Test servlet context initialized; the 3 named tests passed.

### Full Ticketing verification: passed (17:40 UTC)

```powershell
mvn -B verify
```

**Actual Maven output:** `Tests run: 4, Failures: 0, Errors: 0, Skipped: 0`; **`BUILD SUCCESS`**; total time **14.605 s** (completed 2026-11-15 17:40:24 UTC).

- `TicketingApplicationTest`: 1 test passed.
- `TicketingPersistenceConfigurationTest`: 3 tests passed against a fresh real PostgreSQL 16 container (dynamic port `63906` in this run).
- Maven created and Spring Boot repackaged `target/ticketing-0.0.1-SNAPSHOT.jar` successfully.
- The first, unrelated attempt to run Maven from the repository root failed because no `pom.xml` exists there; rerunning from the Ticketing service folder resolved that invocation error. It is **not** recorded as an application/test failure.

## Outstanding checks and limitations

- **Not yet verified:** direct Ticketing application startup through the repository's `docker compose` stack, runtime service-to-service reachability, or the external HTTP health route. The health regression above uses **MockMvc** in the test context rather than a manually started service.
- **CI evidence:** On 2026-11-20, after merging `origin/main` into `4-feat-ticket-purchase` and pushing, the provided GitHub Actions screenshot showed the **Ticketing — Build, Test & Static Analysis** job green (45 s) and the Quality Gate green. This is evidence of a successful Ticketing CI job on the current branch, **not** of a full application deployment or separate teammates' machines. Some CI static-analysis commands may be non-blocking; green job is not proof that every tool enforced a gate.
- **Historical TASK-TKP-02 scope (2026-11-15):** This task did not implement the then-future Flyway V1 business migration, JPA ticket entities, purchase/payment APIs, UI, or Scenario 1 acceptance test. The `0 migrations` output was correct **at that checkpoint**; V1, JPA, simulated payment and the purchase POST API were added in subsequent tasks. The UI and owned-ticket GET remain outside the verified TASK-TKP-11 scope.
- **Project runtime note:** Ticketing now needs reachable PostgreSQL at application startup due to datasource/Flyway/JPA configuration. Local Testcontainers test credentials are isolated from the existing Docker Compose database; no `.env`, Compose or other service settings were changed here.
- **Team coordination:** The PL6 decisions and review gates remain unresolved where indicated in `review.md` and `tasks.md`. This local infrastructure validation does not approve a purchase cardinality, initial ticket status, simulated payment architecture or JWT contract.

**Result for TASK-TKP-02:** Configuration and tests **passed locally on Windows and the Ticketing CI job passed**. Direct Docker Compose service-runtime verification remains pending; no feature-level acceptance result is claimed.


---

## TASK-TKP-02 — Reverification after upstream merge (2026-11-20)

From the repository root, the feature author executed:

```powershell
mvn -f DEV/services/ticketing/pom.xml -B verify
```

**Observed output provided by the feature author:** `Tests run: 4, Failures: 0, Errors: 0, Skipped: 0`; **BUILD SUCCESS**; total 14.648 s. PostgreSQL 16.16 started through Testcontainers 1.21.4; Flyway reported 0 business migrations; executable JAR was generated. After the merge commit was pushed, the Ticketing GitHub Actions job and Quality Gate were successful. This confirms the infrastructure regression checks, not purchase behavior.

## TASK-TKP-01 — Scenario 1 test-first baseline (source prepared 2026-11-20)

- **Test file:** `DEV/services/ticketing/src/test/java/com/metroisjustabus/ticketing/TicketPurchaseAcceptanceTest.java`
- **Test method:** `purchase_AuthenticatedPassengerApprovedPayment_IssuesOnePersistedTicket`
- **Traceability:** `REQ-TKP-02`, `REQ-TKP-03`, `REQ-TKP-04`, `REQ-TKP-09`, `REQ-TKP-11`; Scenario 1; TASK-TKP-01.
- **Assumptions:** one ticket per purchase, initial `COMPRADO`, provisional POST/GET API shapes and 201 response; explicit list for team approval in `review.md` §1.1.
- **Test environment:** Spring Boot/JUnit/MockMvc + isolated PostgreSQL 16 Testcontainers (`ticketing_db`), no H2 or mocked persistence. JWT signed test fixture with Core-shaped claims `sub`/`role`/`ver`/`iat`/`exp` (does not test real Core session revocation). Proposed configuration for the future approved-payment test adapter: `ticketing.payment.simulator.default-outcome=APPROVED`; **no payment adapter yet exists**.
- **Assertions prepared:** `POST /api/v1/ticketing/purchases` yields 201/COMPLETED/COMPRADO and IDs; exactly one persisted purchase, one ticket with owner/type, no activation/consumption; `GET /api/v1/ticketing/tickets` lists the issued ticket. Test-only fixture is inserted when `ticket_types` exists; no product migration is created by the acceptance test.
- **Expected first failing boundary at test authoring time:** before the purchase controller existed, the first run was expected to receive HTTP **404 instead of 201**; the exact outcome needed real execution. At that earlier stage, before Flyway V1, the ticket-type fixture could not be inserted. **The actual observed RED is recorded immediately below; Flyway V1 was subsequently added**. Neither baseline scaffolding nor this RED proves purchase completion.
- **Actual run (developer Windows 11, 2026-11-20 16:35 UTC):** `mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=TicketPurchaseAcceptanceTest" test` was executed from repository root. The test compiled; Docker Testcontainers 1.21.4 started PostgreSQL 16.16 (`ticketing_db`), Flyway/JPA and Spring Boot initialized successfully. **Observed behavioral RED:** `Status expected:<201> but was:<404>` at `TicketPurchaseAcceptanceTest.java:103`; `Tests run: 1, Failures: 1, Errors: 0, Skipped: 0`, `BUILD FAILURE`. Spring routed the POST to `ResourceHttpRequestHandler` because there is no purchase controller. This is the intended initial failing baseline, **not** successful acceptance or persistence validation. Test execution took 24.255 s. Source: developer-provided Maven output.
- **Command to reproduce/recheck the acceptance test later (repository root):**

```powershell
mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=TicketPurchaseAcceptanceTest" test
```

**Acceptance gate (historical checkpoint):** The initial behavioral RED was **recorded and satisfied**. The original acceptance test has **not been rerun against the TASK-TKP-11 source**; the purchase/payment/persistence path has since been exercised in separate selected integration tests, but the owned-ticket GET is pending TASK-TKP-13. Do not claim the original Scenario 1 GREEN based on the selected TASK-TKP-11 run.


---

## TASK-TKP-03 — Flyway migration and PostgreSQL constraints (verified locally 2026-11-20)

**Observed local result:** From the repository root at 16:50 UTC on 2026-11-20, the developer executed `mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=TicketingSchemaMigrationTest,TicketingPersistenceConfigurationTest" test`. **BUILD SUCCESS**, **10 tests passed** (7 migration/integrity + 3 configuration), 0 failures, 0 errors, 0 skipped; 27.162 s total. PostgreSQL 16.16 via Testcontainers 1.21.4. Flyway validated and applied V1 to a fresh database and reported zero new migrations on a second invocation. Source: developer-provided complete Maven log.

- **Migration:** `DEV/services/ticketing/src/main/resources/db/migration/V1__create_ticketing_purchase_tables.sql`.
- **Tests:** `DEV/services/ticketing/src/test/java/com/metroisjustabus/ticketing/TicketingSchemaMigrationTest.java`.
- **Catalogue fixtures:** `DEV/services/ticketing/src/test/resources/db/fixtures/ticket_types.sql` — four fixed UUIDs/codes and illustrative test-only amounts; **not** production ticket prices or an automatic production seed.
- **Traceability:** `TASK-TKP-03`, `REQ-TKP-01`, `REQ-TKP-04`, `REQ-TKP-05`, `REQ-TKP-09`, `REQ-TKP-10`, `REQ-TKP-11`; Scenarios 1/4/7/8; `design.md` §2.1.
- **Provisional constraint to confirm with the team before PR:** `tickets.purchase_id UNIQUE` implements `DEC-TKP-01` (at most one ticket per purchase). Ticket states follow the five Portuguese values in `RF-025`; `DEC-TKP-02` uses `COMPRADO` as the default.
- **Excluded from TASK-TKP-03:** no purchase endpoint, no payment service, no JPA entities at the time of that verification, no Core DB foreign keys, no catalogue administration and no invented official fare/expiry settings.

**Run from repository root with Docker Desktop running:**

```powershell
mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=TicketingSchemaMigrationTest,TicketingPersistenceConfigurationTest" test
```

**Observed checks:** Flyway applied `V1__create_ticketing_purchase_tables.sql` to a fresh PostgreSQL 16 database (`Successfully applied 1 migration ... now at version v1`); subsequent `flyway.migrate()` returned no further migration. All 10 selected tests passed.

**Expected interim behavior:** The earlier acceptance test `TicketPurchaseAcceptanceTest` will continue to fail with 404 until a purchase REST controller exists. Therefore, `mvn verify` across all Ticketing tests is **not expected to be green yet**; do not misreport this as a regression caused by `TASK-TKP-03`.


---

## TASK-TKP-04 — JPA persistence mappings and repositories (preparation, later verified 2026-11-20)

**Historical preparation:** The following classes, test methods and test command were prepared before the developer executed the tests. **The successful execution is now recorded in the dedicated verified-result section below (18/18).**

- **Entities:** `catalogue/TicketType.java`, `purchase/Purchase.java`, `ticket/Ticket.java`, `ticket/TicketState.java` under `DEV/services/ticketing/src/main/java/com/metroisjustabus/ticketing/`. Mappings match the **existing, already-applied** Flyway V1. Purchase status and ticket state are separate; ticket states use RF-025 Portuguese values **provisionally**. Core's passenger UUID is stored without a cross-DB FK.
- **Repositories:** `TicketTypeRepository`, `PurchaseRepository` (passenger + key lookup; `findByIdForUpdate` requiring an active transaction), and `TicketRepository` (owner-scoped reads). There are no controller endpoints or payment processing side effects.
- **Test class:** `DEV/services/ticketing/src/test/java/com/metroisjustabus/ticketing/TicketingRepositoryIntegrationTest.java`, eight tests with PostgreSQL 16 Testcontainers, `@DataJpaTest`, Flyway V1, Hibernate `ddl-auto=validate`, and rollback after each test:
  - `catalogue_AvailableType_FindsCodeAndPrice`
  - `purchase_ValidOperation_FindsByPassengerAndIdempotencyKey`
  - `purchase_SamePassengerAndKey_RejectsDuplicate`
  - `purchase_SamePaymentOperation_RejectsDuplicate`
  - `purchase_ExistingOperation_CanBeLockedForUpdate`
  - `ticket_IssuedTicket_RetainsPurchaseTypeStateAndValidity`
  - `ticket_OwnerScopedQuery_ExcludesOtherPassengerTickets`
  - `ticket_DuplicatePurchaseIssue_RejectsSecondTicket`

**Run from repository root, with Docker Desktop started:**

```powershell
mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=TicketingRepositoryIntegrationTest,TicketingSchemaMigrationTest,TicketingPersistenceConfigurationTest" test
```

**Observed afterward:** The developer executed the 18 selected tests successfully (8 repository, 7 migration, 3 infrastructure); see the following verified-result section. The separate `TicketPurchaseAcceptanceTest` remains at the missing-purchase-API RED boundary; a complete `mvn verify` has **not** been reported green with the current source.

**Human review before PR:** `DEC-TKP-01` one ticket per purchase and the canonical ticket-state encoding still need team confirmation (the migration's uniqueness and RF-025 Portuguese values were provisionally accepted for ongoing implementation). The status-transition protocol for purchases/payment is intentionally not fixed by this task.


---

## TASK-TKP-04 — JPA repositories: developer-verified local result (2026-11-20 17:15 UTC)

**Actual developer command (repository root):**

```powershell
mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=TicketingRepositoryIntegrationTest,TicketingSchemaMigrationTest,TicketingPersistenceConfigurationTest" test
```

**Observed:** `BUILD SUCCESS`; **18 tests passed** (8 JPA/repository, 7 migration, 3 infrastructure), 0 failures/errors/skips; 28.856 s. PostgreSQL 16.16 Testcontainers, Flyway V1, 3 JPA repositories, Hibernate schema validation successful. An earlier attempt to run these tests failed because PostgreSQL `CHAR(3)` currency columns mapped as JDBC `VARCHAR`; `@JdbcTypeCode(SqlTypes.CHAR)` corrected `Purchase.currencySnapshot` and `TicketType.currencyCode` without editing Flyway V1. Duplicate-key SQL errors deliberately produced by negative tests were expected and assertions passed. No Core integration or full purchase acceptance is implied.

## TASK-TKP-05 — JWT authentication, Core revocation and RBAC (prepared and locally verified 2026-11-20)

**Implementation and verified local testing:** Spring Security security chain, JJWT `0.12.5` (matching Core), HMAC/expiry/claim checks and Core `GET /api/v1/auth/me` per protected operation. Core verifies active `tokenVersion`; Ticketing matches returned `id`/`role` with verified signed claims. Health remains anonymous; catalogue GET remains public; purchases/tickets are passenger-only, catalogue writes staff-only; unlisted endpoints are denied by default. JWT missing/invalid/revoked → `401`, valid staff on passenger route → `403`, Core unavailable/5xx/unparseable response → `503` (fail closed). The Core request has bounded connect/read timeouts and propagates a validated correlation ID.

**New verification sources:** `TicketingAuthorizationIntegrationTest` (10 security/MockMvc/PostgreSQL tests, with a Core *test double*), `CoreIdentityClientHttpTest` (3 outbound HTTP contract tests with `MockRestServiceServer`), `TicketingJwtVerifierTest` (2 JJWT signature/claim tests including a 64-byte-secret token). These tests do **not** replace a real Core login/logout integration check. The existing `TicketPurchaseAcceptanceTest` now stubs **only Core authentication** to preserve its original RED boundary at missing `POST /purchases`; PostgreSQL and future payment remain real.

**Run from repository root with Docker Desktop running:**

```powershell
mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=TicketingAuthorizationIntegrationTest,CoreIdentityClientHttpTest,TicketingJwtVerifierTest,TicketingRepositoryIntegrationTest,TicketingSchemaMigrationTest,TicketingPersistenceConfigurationTest" test
```

**Observed local run (developer Windows 11, 2026-11-20 18:12 UTC):** `BUILD SUCCESS`; **33 tests passed, 0 failures, 0 errors, 0 skipped**, total **41.105 s**. Breakdown: `CoreIdentityClientHttpTest` **3/3**, `TicketingAuthorizationIntegrationTest` **10/10**, `TicketingJwtVerifierTest` **2/2**, `TicketingPersistenceConfigurationTest` **3/3**, `TicketingRepositoryIntegrationTest` **8/8**, and `TicketingSchemaMigrationTest` **7/7**. Docker Desktop/Testcontainers started PostgreSQL 16.16, Flyway applied V1 and Hibernate validated the JPA schema. Source: developer-provided Maven log. **These tests used a Core HTTP test double rather than a real running Core.** The standalone purchase acceptance test was deliberately excluded and **has not been rerun since the TASK-TKP-05 Core-authentication test adjustment**. Its last observed run was RED (404 vs 201, before that adjustment); it is expected to remain RED until the purchase controller exists. No green `mvn verify` with the new feature has been observed. Before integrated sign-off, run real Core login → Ticketing protected request → Core logout → same JWT rejected with `401`, plus forced Core outage → `503`; do not log JWTs or credentials.


## TASK-TKP-06 — DTOs, request/header validation and standardized errors (locally verified 2026-11-21)

**Scope:** Contract-level Java records for catalogue/purchase/ticket responses; `@NotNull` purchase type UUID; reusable `Idempotency-Key` header validation (non-blank, <=255 characters, no normalization); `@RestControllerAdvice`/exception types preserving `{ "error": { "code": "...", "message": "..." } }`. No production purchase/catalogue/ticket REST controller was added, and no payment behavior is claimed.

**Test file:** `DEV/services/ticketing/src/test/java/com/metroisjustabus/ticketing/TicketingApiContractTest.java` (**15 prepared JUnit tests**). Uses standalone MockMvc with a **test-only** contract controller and Jakarta validator. It checks valid/invalid purchase JSON, required/malformed/oversized idempotency header, DTO serialization and absence of sensitive properties, and generic `404`, `409`, `422`, `500` error mapping. It does not exercise Spring Security or PostgreSQL; these already have separate TASK-TKP-03/04/05 tests.

**Requested local command (from repository root):**

```powershell
mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=TicketingApiContractTest,TicketingAuthorizationIntegrationTest,TicketingJwtVerifierTest,CoreIdentityClientHttpTest,TicketingRepositoryIntegrationTest,TicketingSchemaMigrationTest,TicketingPersistenceConfigurationTest" test
```

**Observed execution (developer, 2026-11-21 00:31 UTC):** `BUILD SUCCESS`, **48/48 selected tests**, 0 failures, errors or skips, 41.263 s. Breakdown: `TicketingApiContractTest` 15, and 33 prior security/persistence/regression tests. Source: full Maven log provided by the developer. This **excludes** the `TicketPurchaseAcceptanceTest` still in the test-first RED phase and is not a green `mvn verify`.

**Limitations and decisions:** The test-only purchase endpoint is not a real purchase API; Scenario 1 remains RED until TASK-TKP-09–13 deliver issuance and retrieval. `DEC-TKP-01/02/03` remain provisional; `DEC-TKP-04` (idempotency replay/pending HTTP semantics) remains open for the team before TASK-TKP-09. The catalogue API field name `validityPolicy` is proposed and must be confirmed before the PR.


---

## TASK-TKP-07 — Read-only catalogue API (locally verified 2026-11-21)

**Production source:** `catalogue/TicketCatalogueService.java` + `catalogue/api/TicketCatalogueController.java` under the Ticketing service; the endpoint is `GET /api/v1/ticketing/ticket-types`. It reads `TicketTypeRepository.findByAvailableTrueOrderByCodeAsc()` and maps each persisted item to the existing DTO. No staff catalogue management, payment behavior, seed prices or writes were implemented. Current security configuration allows anonymous reads and rejects anonymous writes; catalogue visibility must be reviewed with the team before PR.

**Test class:** `DEV/services/ticketing/src/test/java/com/metroisjustabus/ticketing/TicketCatalogueIntegrationTest.java` (**6 test methods**), using real PostgreSQL 16 via Testcontainers, Spring MockMvc and the **test-only** `db/fixtures/ticket_types.sql` data. Assertions cover four configured types, configured prices/validity/limits/order, unavailable filtering, a changed stored price, an empty catalogue, no changes to persisted rows on GET and rejection of anonymous writes. Source code inspection is **not** evidence of a successful database or HTTP test run.

**Run from repository root, Docker Desktop running:**

```powershell
mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=TicketCatalogueIntegrationTest,TicketingApiContractTest,TicketingAuthorizationIntegrationTest,CoreIdentityClientHttpTest,TicketingJwtVerifierTest,TicketingRepositoryIntegrationTest,TicketingSchemaMigrationTest,TicketingPersistenceConfigurationTest" test
```

**Observed from developer-provided Maven log (2026-11-21 00:39 UTC):** `BUILD SUCCESS`, **54/54 selected tests PASS** (6 new catalogue + 48 previous), 0 failures/errors/skips; 42.656 s. The log confirms Spring Boot 3.3.5, Java 21, PostgreSQL 16.16/Testcontainers and successful Flyway V1. This selected run excludes the still-RED purchase acceptance test; it is not evidence that `mvn verify` or deployed integration is green. Purchase Scenario 1 is still deliberately excluded; a full successful purchase, real Core login/logout integration, production catalogue configuration and a green GitHub Actions CI are not claimed.

---

## TASK-TKP-08 — In-process simulated payment gateway (verified locally 2026-11-21)

**Source:** `purchase/payment/PaymentGateway.java` (replaceable port); `PaymentRequest`, `PaymentResult`, `PaymentOutcome`, `PaymentState`, `PaymentStatus`, `PaymentReversalOutcome`, `SimulatorMode`; Spring-managed `SimulatedPaymentGateway` implementation. `application.properties` exposes the server-side variables `PAYMENT_SIMULATOR_MODE` (default `APPROVE`) and `PAYMENT_SIMULATOR_LATENCY_MS` (default `0`, bounded to 0–30000). No HTTP endpoint or production banking integration is introduced.

**Semantics:** operation ID is a stable UUID; each ID is associated with one amount/currency and cannot be replayed with a different price. `APPROVE` returns confirmed approval; `REJECT` definite rejection; `TIMEOUT_BEFORE_PROCESSING` returns unknown and remains unresolved; `TIMEOUT_AFTER_APPROVAL` returns unknown but simulator `lookup` shows approved (for explicit reconciliation). Reusing an operation ID has no second effect, including concurrent calls. Technical reversal changes approved to reversed and is idempotent; a reversed operation cannot be reapproved via a retry. Server configuration, never a client HTTP header, chooses fault injection.

**Tests run and passed locally:** `SimulatedPaymentGatewayTest` (**15 methods**) checks approval/rejection/ambiguous timeout, lookup, duplicate IDs (same vs changed payload), concurrent callers, reversal, invalid requests, and Spring configuration binding. Suggested command from repository root (Docker Desktop running, existing RED acceptance test excluded):

```powershell
mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=SimulatedPaymentGatewayTest,TicketCatalogueIntegrationTest,TicketingApiContractTest,TicketingAuthorizationIntegrationTest,CoreIdentityClientHttpTest,TicketingJwtVerifierTest,TicketingRepositoryIntegrationTest,TicketingSchemaMigrationTest,TicketingPersistenceConfigurationTest" test
```

**Observed from user-provided Maven log (2026-11-21 00:54 UTC):** `BUILD SUCCESS`, **69/69 selected tests PASS** (15 new + 54 prior), 0 failures/errors/skips; 43.963 seconds. This selected command excludes the still-RED Scenario 1 purchase test. The simulated operation ledger is **process-local and not durable over restart**. Restart-safe payments, full Saga/recovery, live Core-to-Ticketing integration and approved-payment ticket issuance remain unverified. The in-process adapter is a provisional implementation pending team architecture review before PR; it does not make the entire payment flow complete.


---

## TASK-TKP-09 — Atomic PostgreSQL purchase claim (prepared 2026-11-21; Maven pending)

**Source:** `purchase/PurchaseOperationService.java`, `PurchaseRequestFingerprint.java`, `PurchaseClaimResult.java`, `IdempotencyPayloadMismatchException.java`. `PurchaseOperationClaimIntegrationTest.java` contains **12 new tests**, all requiring actual local execution. No Flyway migration or changes outside the Ticketing feature.

**Claim semantics:** Scope uniqueness to `(verified_passenger_id, opaque Idempotency-Key)` using the existing V1 unique constraint and `INSERT ... ON CONFLICT DO NOTHING` under a short, independent READ COMMITTED transaction. A request-body fingerprint is the SHA-256 of canonical `ticketTypeId=<UUID>`; at present `CreatePurchaseRequest` has no other client-controlled fields. Only the winner's result has `mayInitiatePayment() == true`; replays reuse the persisted purchase ID, payment operation ID, amount/currency snapshot and current purchase status. A different `ticketTypeId` with the same scoped key raises an internal domain mismatch exception. The service makes **zero** calls to the simulated gateway, and the future orchestration is responsible for obeying the first-claim result. Key retention and HTTP status on retries/mismatch remain pending `DEC-TKP-04`/team approval.

**Concurrency/restart limitation:** PostgreSQL makes the claim durable and serializes contenders on the unique key, but the in-process simulated gateway remains **non-durable across application restarts**. A claim stuck at `PENDING_PAYMENT` is not automatically retried or leased; explicit reconciliation and Saga compensation are TASK-TKP-12 work. No ticket issuance is performed by the claim service. The preexisting `tickets.purchase_id UNIQUE` is exercised by two concurrent attempted ticket writes in a database integration test; this does not mean TASK-TKP-10 atomic approved-payment issuance exists.

**Run from repository root (Docker Desktop running):**

```powershell
mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=PurchaseOperationClaimIntegrationTest,SimulatedPaymentGatewayTest,TicketCatalogueIntegrationTest,TicketingApiContractTest,TicketingAuthorizationIntegrationTest,CoreIdentityClientHttpTest,TicketingJwtVerifierTest,TicketingRepositoryIntegrationTest,TicketingSchemaMigrationTest,TicketingPersistenceConfigurationTest" test
```

**Expected, NOT yet observed:** **81 selected tests** (12 new + 69 previously passed), zero failures/errors. The initial RED acceptance test is deliberately excluded. Do not mark TASK-TKP-09 passed until the user provides a Maven log; no success is claimed for live Core, deployed CI or complete purchase flow.


## TASK-TKP-09 — Developer-verified selected Maven result (2026-11-21 01:19–01:20 UTC)

The developer executed (from repository root) the previously documented `-Dtest=PurchaseOperationClaimIntegrationTest,SimulatedPaymentGatewayTest,TicketCatalogueIntegrationTest,TicketingApiContractTest,TicketingAuthorizationIntegrationTest,CoreIdentityClientHttpTest,TicketingJwtVerifierTest,TicketingRepositoryIntegrationTest,TicketingSchemaMigrationTest,TicketingPersistenceConfigurationTest` command. The full console log confirms `BUILD SUCCESS`, **81/81 selected tests**, `Failures: 0`, `Errors: 0`, `Skipped: 0`. The **12 new** tests in `PurchaseOperationClaimIntegrationTest` passed with PostgreSQL 16/Testcontainers; historical selected regression tests remained green. Duplicate-key SQL messages came from asserted negative tests. **No complete purchase REST acceptance test was included.**

## TASK-TKP-10 — Approved payment and atomic issuance (prepared; Maven pending)

**Code prepared:** `PurchaseWorkflowService`, `PurchaseIssuanceService`, `PurchaseProcessingResult` and `IssuedTicketResult` in `DEV/services/ticketing/src/main/java/com/metroisjustabus/ticketing/purchase/`. No Flyway migration, Core source, payment adapter or public REST endpoint changed.

**Tests prepared:** `PurchaseIssuanceIntegrationTest` (**14 JUnit 5 tests**) uses real PostgreSQL 16/Testcontainers and a mocked payment *boundary only*. `PurchaseWorkflowSimulatorIntegrationTest` (**2 JUnit 5 tests**) uses the **real in-process simulated gateway** together with Spring Boot and PostgreSQL for approved purchase and replay. Covers approved one-/ten-journey tickets, pass not activated at purchase, completion/one ticket persisted atomically, replay and concurrent finalization, rejection/unknown/no ticket, gateway failure, bad payment operation ID, forced persistence rollback, and payment executed outside DB transaction. Scenario 7 has service/DB-level coverage; full Scenario 1 remains RED until purchase POST and owned ticket GET endpoints exist.

**Run locally from repository root with Docker Desktop running:**

```powershell
mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=PurchaseWorkflowSimulatorIntegrationTest,PurchaseIssuanceIntegrationTest,PurchaseOperationClaimIntegrationTest,SimulatedPaymentGatewayTest,TicketCatalogueIntegrationTest,TicketingApiContractTest,TicketingAuthorizationIntegrationTest,CoreIdentityClientHttpTest,TicketingJwtVerifierTest,TicketingRepositoryIntegrationTest,TicketingSchemaMigrationTest,TicketingPersistenceConfigurationTest" test
```

**Expected, NOT observed:** **97 selected tests** (16 new + 81 previously developer-verified), zero failures/errors/skips. The test-first `TicketPurchaseAcceptanceTest` is excluded because its HTTP purchase and ticket list routes are still missing. Do not claim full-suite green, live Core–Ticketing auth, successful Saga compensation, or durability of the in-memory payment simulator across restarts.

**Known remaining risks:** Rejected/unknown payments remain durably `PENDING_PAYMENT` pending TASK-TKP-12's state machine and reconciliation; approval followed by DB failure can leave paid-but-unissued external state until explicit compensation/recovery. Public HTTP retry semantics (`DEC-TKP-04`), the simulator deployment architecture (G2) and ticket-state encoding (G1) still require team review before the PR.


## TASK-TKP-10 — Developer-verified selected Maven result (2026-11-21 01:33 UTC)

The developer ran the documented selected TASK-TKP-10 command against Java 21, Spring Boot and real PostgreSQL 16/Testcontainers. The supplied full log confirms `BUILD SUCCESS` and **97/97 selected tests**, `Failures: 0`, `Errors: 0`, `Skipped: 0` (**16 TASK-TKP-10 new methods + 81 prior**). A PostgreSQL length violation (SQLState 22001) occurs in the **expected negative rollback test** and does not represent a failing test. The full REST acceptance test was excluded; 97/97 does **not** imply `mvn verify` or live Core/gateway integration passed.

## TASK-TKP-11 — REST purchase endpoint (prepared 2026-11-21; verified locally after regression fix)

**Scope:** `POST /api/v1/ticketing/purchases` production controller with Core-verified `TicketingPrincipal`, required opaque `Idempotency-Key`, `@Valid CreatePurchaseRequest` and a persisted price/currency DTO snapshot. Added typed `TicketTypeUnavailableException` and applied it in `PurchaseOperationService` for new invalid/unavailable catalogue items, avoiding a generic 500. Existing domain key-payload mismatch maps to 409. `201` newly completed, `200` completed replay, `202` pending/unknown, `409` different request with reused key, `404` unavailable type, `422` immediate definitive payment rejection; invalid body/header 400; security 401/403/503 as before. Explicit payment refusal currently leaves `PENDING_PAYMENT` durable state (TASK-TKP-12 missing); an unknown/exception is never converted into success. All replay/pending response codes remain provisional pending **DEC-TKP-04** team review. No schema migration, Nginx config, Core source or payment simulator implementation changed.

**New tests prepared and subsequently executed locally:**

- `TicketPurchaseEndpointIntegrationTest`: **19** JUnit methods; real Spring Boot MockMvc/security/JWT, real PostgreSQL 16/Testcontainers, mocked Core validation and payment boundary only; checks new 201, replay 200, same-key mismatch 409, passenger isolation, malformed/missing headers/body 400, unavailable type 404, rejection 422, unknown 202/no duplicate payment, gateway exception 500/no false completion, 401/403 auth denial before any payment/DB write, revoked 401, Core unavailable 503 and correlation propagation.
- `TicketPurchaseHttpSimulatorIntegrationTest`: **1** JUnit method; same real MVC/JWT/PostgreSQL with actual in-process payment simulator, Core lookup stubbed; asserts first 201, identical replay 200, exactly one ticket in PostgreSQL.

**Command from repository root with Docker Desktop:**

```powershell
mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=TicketPurchaseEndpointIntegrationTest,TicketPurchaseHttpSimulatorIntegrationTest,PurchaseWorkflowSimulatorIntegrationTest,PurchaseIssuanceIntegrationTest,PurchaseOperationClaimIntegrationTest,SimulatedPaymentGatewayTest,TicketCatalogueIntegrationTest,TicketingApiContractTest,TicketingAuthorizationIntegrationTest,CoreIdentityClientHttpTest,TicketingJwtVerifierTest,TicketingRepositoryIntegrationTest,TicketingSchemaMigrationTest,TicketingPersistenceConfigurationTest" test
```

**Expectation recorded before the developer run:** **117 selected tests** (20 new + 97 prior). The original test-first `TicketPurchaseAcceptanceTest` also verifies `GET /api/v1/ticketing/tickets`, not yet implemented until TASK-TKP-13, and was intentionally excluded. The observed failure, correction and successful rerun are recorded immediately below. Live Nginx/real Core integration, Saga compensation and in-memory simulator restart durability remain unverified; do not label the complete Scenario 1 GREEN or claim final PR readiness on selected tests alone.


## TASK-TKP-11 — Developer execution, regression fix and verified result (2026-11-21)

**First selected run (finished 01:43:03 UTC):** The developer ran the TASK-TKP-11 command above from the repository root, with Java 21, Spring Boot 3.3.5 and PostgreSQL 16.16 via Testcontainers 1.21.4. Maven reported **117 tests, 1 failure, 0 errors, 0 skipped; BUILD FAILURE**. All **20 new TASK-TKP-11 tests** passed (19 in `TicketPurchaseEndpointIntegrationTest`; 1 in `TicketPurchaseHttpSimulatorIntegrationTest`). The sole failure was the preexisting TASK-TKP-09 method `PurchaseOperationClaimIntegrationTest.unconfiguredOrUnavailableTicketType_CannotCreateNewClaim` (line 203): it expected `IllegalArgumentException`, but the TASK-TKP-11 domain improvement now throws `TicketTypeUnavailableException` for an unavailable ticket type. This was a stale test assertion, not a failed purchase or a database regression.

**Correction applied:** Updated the **two** `assertThrows` expectations in the existing `PurchaseOperationClaimIntegrationTest.java` method to `TicketTypeUnavailableException`, preserving the TASK-TKP-11 production behavior and its `404` HTTP mapping. No production code change or migration was required for this regression fix.

**Developer rerun (finished 01:46:11 UTC):** Repeated the exact selected command above. **`BUILD SUCCESS` — 117/117 tests, 0 failures, 0 errors, 0 skipped; total time 56.312 s.** The new HTTP tests were **19/19 + 1/1**, and all **97 prior selected tests**, including the corrected TASK-TKP-09 regression (12/12), passed. Spring Boot/JPA/Flyway V1 and real PostgreSQL 16.16 Testcontainers were exercised. Expected negative-test SQL messages (`23505` uniqueness violations and `22001` oversized field) appeared but did not fail tests. Spring's generated development security password and default `open-in-view` warnings remain configuration follow-ups before deployment.

**Verification boundary / next gate:** The successful result is the **selected TASK-TKP-02–11 local test run**, not a current full `mvn verify`, not a rerun of `TicketPurchaseAcceptanceTest`, and not a deployed, real-Core login/logout/revocation test. The missing `GET /api/v1/ticketing/tickets` is planned for TASK-TKP-13; TASK-TKP-12 must still address rejection/timeout persistence and payment reconciliation/compensation. `DEC-TKP-04` HTTP replay/pending behavior and the internal simulator architecture remain provisional for team review before PR. No post-TKP-11 CI or push is claimed.


---

## TASK-TKP-12 — Rejection, timeout, compensation and safe recovery (source prepared, 2026-11-21)

**Starting point:** The user's current ZIP `ADS_PL2_MetroIsJustABus(5).zip` contains the TASK-TKP-09–11 purchase code and the last observed 117/117 selected regression results. Some introductory wording in `tasks.md`/`design.md` still referred to earlier unexecuted checkpoint states and was updated; the observed source of test evidence is the prior developer log, not this model's compilation.

**Source changes:** Durable statuses (`REJECTED`, `PAYMENT_UNKNOWN`, `PAYMENT_APPROVED`, `COMPENSATING`, `COMPENSATION_PENDING`, `COMPENSATED`), short PostgreSQL V2 recovery lease and attempt counter, a `lookup`-only bounded reconciliation service, opt-in scheduler, technical reversal after confirmed approval and failed issuance. A 500 on gateway communication failure still contains a recoverable purchase; repeated confirmed refusal now returns 422 instead of misleading 202; unknown stays HTTP 202. Existing TKP-10 real DB rollback test is preserved and adapted to isolate transactional rollback from the new compensation path.

**Added/updated validation methods:**

- `PurchaseRecoveryIntegrationTest` — **14 new tests** for durable refusal, ambiguity, stable payment operation, approved/rejected/reversed provider lookup, missing reference, lookup failure, durable 3-attempt budget, no DB transaction during lookup, confirmed reversal, failed/unverifiable reversal, and concurrent lease ownership.
- `PaymentAfterApprovalRecoveryIntegrationTest` — **2 new tests** with the real in-process simulator in `TIMEOUT_AFTER_APPROVAL` mode, confirming recovery by lookup with one persisted ticket and stable operation identity.
- `PaymentBeforeProcessingRecoveryIntegrationTest` — **1 new test** with the real in-process simulator in `TIMEOUT_BEFORE_PROCESSING` mode; ambiguity never issues a ticket or reauthorizes.
- `TicketPurchaseEndpointIntegrationTest` — **2 new methods** for rejected same-key replay and verified technical compensation replay, plus updated existing expectations for durable `REJECTED`/`PAYMENT_UNKNOWN`.
- `TicketingSchemaMigrationTest` — **1 new method** verifies Flyway V2 and its three new recovery columns.
- `PurchaseIssuanceIntegrationTest` — updated expected durable statuses; preserved the original PostgreSQL rollback assertion through direct `finalizeApproved` failure.

**Run from the repository root (Windows PowerShell; Docker Desktop running):**

```powershell
mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=PurchaseRecoveryIntegrationTest,PaymentAfterApprovalRecoveryIntegrationTest,PaymentBeforeProcessingRecoveryIntegrationTest,TicketPurchaseEndpointIntegrationTest,TicketPurchaseHttpSimulatorIntegrationTest,PurchaseWorkflowSimulatorIntegrationTest,PurchaseIssuanceIntegrationTest,PurchaseOperationClaimIntegrationTest,SimulatedPaymentGatewayTest,TicketCatalogueIntegrationTest,TicketingApiContractTest,TicketingAuthorizationIntegrationTest,CoreIdentityClientHttpTest,TicketingJwtVerifierTest,TicketingRepositoryIntegrationTest,TicketingSchemaMigrationTest,TicketingPersistenceConfigurationTest" test
```

**Expected (not observed):** **137 selected tests** (117 previously observed + 20 new), 0 failures/errors/skips, `BUILD SUCCESS`. Until the developer runs this command and provides the actual output, mark TASK-TKP-12 **NOT RUN / PENDING**, not PASS. The historic `TicketPurchaseAcceptanceTest` remains excluded until TASK-TKP-13 implements owned-ticket GET.

**Known limitations and approval gates:** Background recovery is disabled by default pending G2; controlled `reconcile(UUID)` is not an external REST endpoint. Unknown or `NOT_FOUND` payment state can never justify duplicate authorization. Reversal `NOT_FOUND`/`NOT_REVERSIBLE`/exception is not proof of compensation. A lost in-memory simulator map across restart may leave an unresolved operation requiring an approved durable provider or operator reconciliation; after the finite recovery budget it will not poll indefinitely. Full deployed Saga, live Core JWT/login/logout and service-down Notifications Scenario 9 remain **NOT RUN/BLOCKED**; `DEC-TKP-04` HTTP replay mapping and key retention remain provisional. No external payment, real charge/refund or cross-service 2PC exists.


---

## TASK-TKP-12 — Developer Maven confirmation (2026-11-21 12:31 UTC)

**User-supplied terminal log** `Texto colado(20261121-123308).txt` (the user reported the terminal capture began after the Maven startup lines, but the final build summary is present). The exact selected Maven command is recorded in the previous TASK-TKP-12 section. **Observed:** `Tests run: 137, Failures: 0, Errors: 0, Skipped: 0`; **`BUILD SUCCESS`**; total time **01:05 min**, finished **2026-11-21T12:31:37Z**. The three newly added recovery test classes completed (14 + 2 + 1 tests); the two extra endpoint tests and the new Flyway V2 migration test account for the remaining three new methods. Existing 117 selected regression tests also passed. Real PostgreSQL 16.16/Testcontainers, Flyway migrations V1/V2, read/write transactions, payment simulator and HTTP security tests were exercised; Core remote validation was mocked in local integration tests. Expected negative-test SQL/log warnings do not indicate failures. **Do not label this a full `mvn verify` or deployed live-Core/Core-outage integration.**

## TASK-TKP-13 — Passenger-scoped My Tickets and original acceptance test rerun (prepared, 2026-11-21)

**Source prepared:** protected `GET /api/v1/ticketing/tickets` obtains the authenticated passenger from the verified Spring Security principal and queries Ticketing's PostgreSQL by `passenger_id`, ordered by `created_at DESC`. The existing `TicketSummaryResponse` exposes `ticketId`, `ticketTypeId`, `ticketTypeName`, state, nullable remaining journeys, nullable first validation and expiry; no owner/payment credentials are serialized. `@EntityGraph` fetches ticket type without lazy-load failures; read transaction is declared read-only; response includes `Cache-Control: no-store`. Unknown query/header `passengerId` does not affect the repository predicate. No change to ticket validation/activation, purchase lifecycle, schema or Core implementation.

**New tests (14 methods, `PassengerTicketsIntegrationTest`):** empty list, two-passenger isolation, query/header ID spoofing, single-ticket fields, null first validation/expiry for unused pass, persisted activated validity, recent-first ordering, no response leakage or DB writes, missing/malformed credentials, staff 403, Core revocation 401, Core unavailable 503, JWT/Core identity mismatch 401. Real PostgreSQL 16 Testcontainers, real MockMvc/JWT filter, and stubbed Core identity boundary.

**Historic test-first acceptance (`TicketPurchaseAcceptanceTest`, one existing method):** Retained its original HTTP 201, purchase/ticket SQL checks and subsequent owner GET assertion. Updated its obsolete simulator property to the actual `ticketing.payment.simulator.mode=APPROVE`; this makes the initial Scenario 1 RED eligible for a genuine rerun. **No GREEN claim until actually executed.** No real Core server is used in this test; the payment simulator and PostgreSQL are real test implementations.

**Developer command from repository root (Docker Desktop required):**

```powershell
mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=TicketPurchaseAcceptanceTest,PassengerTicketsIntegrationTest,PurchaseRecoveryIntegrationTest,PaymentAfterApprovalRecoveryIntegrationTest,PaymentBeforeProcessingRecoveryIntegrationTest,TicketPurchaseEndpointIntegrationTest,TicketPurchaseHttpSimulatorIntegrationTest,PurchaseWorkflowSimulatorIntegrationTest,PurchaseIssuanceIntegrationTest,PurchaseOperationClaimIntegrationTest,SimulatedPaymentGatewayTest,TicketCatalogueIntegrationTest,TicketingApiContractTest,TicketingAuthorizationIntegrationTest,CoreIdentityClientHttpTest,TicketingJwtVerifierTest,TicketingRepositoryIntegrationTest,TicketingSchemaMigrationTest,TicketingPersistenceConfigurationTest" test
```

**Expected, not observed:** **152 selected tests** = 137 previously passed + 14 new owned-ticket tests + 1 previously excluded acceptance test, with `0 failures/errors/skips`, `BUILD SUCCESS`. If a failure occurs, preserve the real log and fix only the observed issue; do not increment the verified count until the user confirms. Live Core login/logout/revocation, Nginx/Compose runtime, Notifications outage and simulator restart recovery remain open gates for TKP-15/G2/G3; the endpoint contract remains provisional under DEC-TKP-03 until team review.


---

## TASK-TKP-13 — Developer Maven verification (2026-11-21 12:47 UTC)

**Evidence:** user-supplied terminal log `Texto colado(20261121-124716).txt` (same selected command listed in the earlier TASK-TKP-13 section; includes original `TicketPurchaseAcceptanceTest`, 14 `PassengerTicketsIntegrationTest` methods and all previous selected classes). Final Maven output:

```text
[INFO] Tests run: 152, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
[INFO] Total time:  01:37 min
[INFO] Finished at: 2026-11-21T12:47:09Z
```

**Observed:** 14/14 passenger-owned ticket GET integration tests, the original ticket purchase acceptance test, and 137/137 selected regressions passed with Java 21, Spring Boot 3.3.5, PostgreSQL 16 Testcontainers, Flyway V1+V2. Spring security/Core identity was exercised via local stubs/mocks, not a deployed Core service. Expected SQL negative-case errors and PowerShell `NativeCommandError` from Java warnings on stderr do not negate Maven `BUILD SUCCESS`.

## TASK-TKP-14 — Prepared frontend implementation and test plan (2026-11-21)

**Code:** `DEV/frontend/src/features/ticketing/` and three new `DEV/frontend/src/pages/` files. Existing frontend files changed only in `src/App.tsx` and `src/components/Navbar.tsx`, with additive routes/links. No npm dependency changes, migrations, backend modifications, or authentication-store edits. The existing gray/white/blue style, buttons, alerts, page headers and spacing are reused.

**Source-only inspection:** TypeScript `transpileModule` (globally installed TypeScript) parsed 16 touched/created frontend `.ts`/`.tsx` files with **zero syntax diagnostics**. This is *not* `tsc -b` typechecking, `vite build`, `eslint`, or Vitest. An attempted `npm ci` inside the isolated authoring container timed out before package resolution; therefore **no frontend green claim is made**.

**Prepared tests:** 7 in `ticketingApi.test.ts` (actual endpoint paths, catalogue values, JWT/header/payload, 202 nullable ticket, 422 error envelope, ambiguous network result, invalid server JSON and own-ticket response) and 10 in `ticketingPages.test.tsx` (catalogue navigation, empty catalogue, guest/staff guard, completed purchase, pending-key retry, ambiguous-key retry, rejected payment/new intent, owned ticket list and empty state). **17 new tests total**, not run. Additionally existing frontend Vitest tests must pass without regression. Server-side authorization remains the security boundary. These mocked frontend tests are not live Core/Compose/E2E verification.

**Developer commands from repository root (Windows PowerShell; Node/npm and Docker Desktop as needed):**

```powershell
cd DEV/frontend
npm.cmd ci
npm.cmd run test:unit
npm.cmd run build
npm.cmd run lint
```

For file-captured output, from `DEV/frontend`:

```powershell
npm.cmd run test:unit 2>&1 | Tee-Object -FilePath tkp14-vitest.log
npm.cmd run build 2>&1 | Tee-Object -FilePath tkp14-build.log
npm.cmd run lint 2>&1 | Tee-Object -FilePath tkp14-lint.log
```

**Expected but not observed:** All 17 new and all existing Vitest tests pass; TypeScript build and lint report no failures. If test counts or failures differ, record the observed result rather than substituting a forecast. A runtime catalogue still depends on staff-configured rows (the backend contains no production prices); direct `npm run dev` Vite mode has no API proxy, while Compose/Nginx is intended for browser integration. TASK-TKP-15 must verify real login, purchase, issuance, My Tickets, Core communication and persistence in the assembled environment.


---

## TASK-TKP-14 — Developer frontend verification (2026-11-21, local Windows PowerShell)

**Evidence:** Developer supplied terminal output for `npm.cmd run test:unit`, followed by successful `npm.cmd run build` and `npm.cmd run lint`, from `DEV/frontend`. The repository contains 17 new TASK-TKP-14 tests and 34 existing tests (auth/register). The **first test execution failed 51/51** because Node.js **26.13.1** exposed an unavailable experimental `localStorage`; all failures originated from `localStorage.clear()` / `localStorage.setItem()` in the test environment. This was an **environment/test harness incompatibility**, not 51 independent application assertions.

**Remediation (process-local, no repository/dependency changes):**

```powershell
$env:NODE_OPTIONS = "--no-experimental-webstorage"
npm.cmd run test:unit 2>&1 | Tee-Object -FilePath tkp14-vitest.log
```

**Observed successful rerun:**

```text
Test Files  10 passed (10)
     Tests  51 passed (51)
  Duration  4.94s
```

All **17 new** ticketing API/component tests and **34 existing** frontend regression tests passed. React Router v7 future-flag warnings and PowerShell `NativeCommandError` for messages written to stderr are non-fatal in this run. The environment workaround was set in the terminal session only; no source file or npm lockfile was changed to resolve it.

**Production build, observed:**

```powershell
npm.cmd run build 2>&1 | Tee-Object -FilePath tkp14-build.log
```

`tsc -b && vite build` succeeded. Vite **6.4.6** transformed **127 modules** and reported **`built in 2.87s`**. Emitted assets were `dist/index.html`, CSS and JS. No typecheck/build error was reported.

**Lint, observed:**

```powershell
npm.cmd run lint 2>&1 | Tee-Object -FilePath tkp14-lint.log
```

`eslint .` returned to the PowerShell prompt without diagnostics or reported errors.

**Status:** TASK-TKP-14 **PASS** for local unit/component regression tests, TypeScript production build and lint. The **full-stack happy-path browser purchase was subsequently observed and database-verified**, as documented below. TASK-TKP-15 should still cover logout/login, restart and service-failure/recovery cases, plus any additional official acceptance conditions. Decisions `DEC-TKP-03/04` and the payment simulator recovery gate remain provisional.


---

## TASK-TKP-14 — Live Docker Compose and browser acceptance evidence (2026-11-21)

**Source of evidence:** Developer-provided Docker CLI output, PowerShell REST responses, browser screenshots of the catalogue/checkout/My Tickets flow, and a PostgreSQL `psql` query. These results are *observations on the local developer environment*, not a CI run.

1. `docker compose up -d --build`: Core, Ticketing, Notifications and Frontend images built, but the initial PostgreSQL container exited with code 126 because `docker/postgres/init-multi-db.sh` had CRLF line endings (`/bin/bash^M: bad interpreter`). The developer applied the LF correction, manually re-ran the DB initializer against the existing partially initialized Postgres volume, and restarted Compose. Subsequent `docker compose ps` displayed **eight services healthy** (Core, Ticketing, Frontend, Nginx, PostgreSQL, Notifications, RabbitMQ, Mailpit). No `docker compose down -v` was necessary.
2. `Invoke-RestMethod http://localhost/api/v1/ticketing/health` returned `status=ok` and `service=ticketing` through Nginx; `GET /api/v1/ticketing/ticket-types` returned an empty catalogue. Frontend showed the correct empty-state message, proving the HTTP path worked without guessing fares.
3. A **demo-only local fixture** was inserted into the developer PostgreSQL `ticket_types` table: `code=DEMO_SINGLE_1`, `name=Demo - Single Journey`, `price_amount=2.50`, `currency_code=EUR`, `journey_limit=1`, `validity_policy=FIRST_ACCEPTED_VALIDATION`, `is_available=TRUE`. This is *not* official fare data and should not be promoted as a production seed. The React catalogue then displayed the configured name, price, journey count, and Buy ticket button.
4. Browser screenshots show an authenticated passenger session, an initially empty My Tickets page, the Confirm Purchase screen for the demo fare, the success indication `Purchase completed. Your ticket has been issued.`, and the My Tickets screen showing one purchased ticket with one journey remaining and dates `Not yet set`. The payment provider was the **in-process simulator**, not a real bank/payment processor.
5. The developer ran an independent read of the actual development DB:

```powershell
docker exec mjb-postgres psql -U mjb -d ticketing_db -c "SELECT t.id AS ticket_id, t.state, t.remaining_journeys, p.status AS purchase_status FROM tickets t JOIN purchases p ON p.id = t.purchase_id ORDER BY t.created_at DESC LIMIT 5;"
```

**Observed output:**

```text
ticket_id                              | state    | remaining_journeys | purchase_status
---------------------------------------+----------+--------------------+----------------
d6e4fb27-3138-41e6-b455-a67fb18e2326 | COMPRADO |                  1 | COMPLETED
(1 row)
```

The UUID matches the ticket displayed in My Tickets. This independently verifies the **happy-path** persistence and association between a completed purchase and exactly one issued ticket in this local database query. It does not prove idempotency under retry in the live deployment, nor post-restart durability or the reliability of the simulator after a restart.

**Remaining before comprehensive sign-off / PR:** Verify logout + login retrieves the same ticket, app restart persistence, production-like Core failure handling, payment timeout/rejection/compensation/reconciliation in Docker, and full repository CI/PL7 checks. Keep demo fixture confined to local development; coordinate provisional decisions with the team. Visual follow-up (nonblocking): present `FIRST_ACCEPTED_VALIDATION` as a human-readable label rather than a raw enum/code.


---

## TASK-TKP-14 — Minor UI wording correction, pending local rerun (2026-11-21)

**Scope:** `FIRST_ACCEPTED_VALIDATION` was observed as a raw technical validity-policy code in the live Ticket Catalogue and Confirm Purchase screenshots. The frontend now displays **“Validity starts on first validation”** at both presentation points using one shared `formatValidityPolicy()` helper. The API, PostgreSQL schema, Flyway migrations, policy identifier and semantics remain unchanged. Other/unknown policy values are left unchanged instead of assuming unsupported expiry durations. No official fares or demo seeding are introduced.

**Regression tests added (NOT YET EXECUTED locally):** two pure presentation tests (known-code mapping and unknown-value fallback) plus one React component test confirming the catalogue and checkout show the same human-readable label. The last **observed** frontend baseline remains **51/51 passed, TypeScript/Vite build passed, ESLint passed**; expected next count is **54 frontend tests** if the existing suite is unchanged. The previously observed backend baseline remains 152/152 selected Maven tests. The developer must rerun the frontend checks and then confirm the label in the deployed Docker frontend.

**Suggested local validation:**

```powershell
cd DEV/frontend
$env:NODE_OPTIONS = "--no-experimental-webstorage"  # Node 26 / jsdom workaround
npm.cmd run test:unit
npm.cmd run build
npm.cmd run lint
cd ../..
docker compose up -d --build frontend
```

After deploying the version containing V3, refresh `http://localhost/tickets/catalogue`; the four default demo types are now provisioned by Flyway, so manual SQL insertion is no longer the bootstrap procedure. Existing same-code rows keep their configured values/availability. The older manually inserted `DEMO_SINGLE_1` remains local historical data and is not copied, changed or removed by V3. Prices in the seed are explicitly illustrative; pass activation/expiry logic remains unchanged.


---

## TASK-TKP-14 — Validity-label regression rerun and visual check (2026-11-21)

**Observed:** After applying `MetroIsJustABus_TKP-14_Validity_Label_Fix.zip`, the developer executed `npm.cmd run test:unit` with Node.js Web Storage experimental behavior disabled in the existing PowerShell session (`NODE_OPTIONS=--no-experimental-webstorage`). Vitest reported:

```text
Test Files  11 passed (11)
     Tests  54 passed (54)
   Start at  13:53:01
   Duration  5.25s
```

The passing suite included `src/features/ticketing/__tests__/presentation.test.ts` (2 tests) and `src/features/ticketing/__tests__/ticketingPages.test.tsx` (11 tests), alongside the existing frontend tests. React Router future-flag warnings were emitted, but there were no test failures.

**Visual evidence:** The developer subsequently supplied a new browser screenshot of the running Ticket Catalogue showing the existing demo fare with the user-facing string **“Validity starts on first validation”** (instead of raw `FIRST_ACCEPTED_VALIDATION`). The existing white card, blue button, spacing, typography and Navbar were retained. This establishes that the deployed frontend presented the updated catalogue label; the corrected checkout label was covered by the unit/component tests but was not separately shown in the latest screenshot.

**Validation boundary:** Local `npm.cmd run build` and `npm.cmd run lint` were confirmed **before** this small wording correction (see above); their **post-correction terminal outputs have not been supplied**. The updated Docker/browser view indicates that a changed frontend bundle was served, but it is not proof of the local post-correction ESLint run. Backend evidence remains **152/152 selected tests PASS** from the preceding checkpoint. Logout/login retrieval of the same purchased ticket and failure/recovery-after-restart scenarios remain unchecked.


---

## TASK-TKP-14 — Session continuity verified after purchase (2026-11-21)

**Developer observation:** After the successful local full-stack browser purchase and independent PostgreSQL verification, the developer **signed out, signed back in using the same test passenger account**, and confirmed that the previously issued ticket remained visible under **My Tickets**. This is evidence of successful authenticated reread across a **new browser login session** using the running Core, Ticketing, Nginx and PostgreSQL services. It does **not** constitute proof of persistence after restarting the Ticketing process or PostgreSQL container.

**Current verified evidence (cumulative, not unique tests):** 152/152 selected Ticketing Maven tests PASS; 54/54 frontend Vitest tests PASS; local frontend TypeScript/Vite build and ESLint PASS **before** the final policy-label wording fix; updated catalogue wording observed running in Docker; live browser purchase/issuance/My Tickets and PostgreSQL persistence PASS; logout/login ticket retrieval PASS. The final policy-label fix has not been followed by separately supplied local build/lint terminal outputs.

**Still to validate before broad PL7/PR claims:** Full `mvn verify`/CI, cross-service failure/timeout/compensation, concurrent live retries, recovery after application restart and the simulator's lost in-memory payment-operation map, Notifications-down scenario, and final team approval of `DEC-TKP-01` through `DEC-TKP-04`. The test fare and test account are local-only; neither is shipped to Git or other developers through a merge.

---

## TASK-TKP-15 — Full-stack scenario validation: test harness prepared (2026-11-21)

**Scope and evidence policy.** This is a new **validation-only** increment after the fourth local commit (`482bdbf`, TKP-12–14). It adds `DEV/frontend/e2e/ticket-purchase.spec.ts` to the existing, team-owned Playwright setup; it does not change application/DB/Compose/CI files or introduce demo fares. The source was checked for TypeScript syntax errors (0 diagnostics) in the patch-generation environment, **not** run against Docker or Playwright there. All outcomes below must remain **Not run** for this new suite until actual user logs are supplied. The earlier 152/152 selected Java and 54/54 Vitest results, browser purchase, PostgreSQL query and logout/login observation are preserved as historical evidence, not silently rerun.

**Test-first context:** TKP-01 previously recorded an actual behavioral RED (404 rather than 201) and later GREEN. TKP-15 extends acceptance/system regression coverage after the implementation exists; no fabricated new RED run is claimed. Regressions discovered by the new tests must be recorded with the actual failures before changing production code.

### Test environment and execution commands

Prerequisites: Docker Desktop running; `docker compose ps` with healthy Core, Ticketing, PostgreSQL, Nginx, Frontend; Ticketing's `PAYMENT_SIMULATOR_MODE` defaults to `APPROVE`; at least **one available configured ticket type in the local development `ticketing_db`**. `DEMO_SINGLE_1` used in the historical browser test was inserted **manually into that developer's local DB**. For new runs, deploy the version containing V3: it bootstraps four available demo types without manual SQL, while preserving existing same-code configuration. This suite creates fresh fictitious `@example.com` test accounts, purchase operations and issued tickets; **do not run against production/shared data**. Tests use the existing Playwright Chromium project and `BASE_URL` (`http://localhost` by default), through the real Nginx/Core/Ticketing/PostgreSQL services. Backend Testcontainers tests do not require this local fixture.

From repository root:

```powershell
# Observe actual Compose service health first:
docker compose ps
cd DEV/frontend
$env:NODE_OPTIONS = '--no-experimental-webstorage'  # optional Node 26 safeguard
# One-time local browser installation, only if Playwright reports it missing:
# npx.cmd playwright install chromium
npm.cmd run test:e2e -- e2e/ticket-purchase.spec.ts --project=chromium --reporter=list
```

If a non-demo approved catalogue row is desired, set `$env:TKP_E2E_TICKET_TYPE_CODE = 'CODE_FROM_YOUR_LOCAL_CATALOGUE'` before the command. Without it, the test selects the first available type returned by the API. The test **fails explicitly** (rather than inventing a fare or reporting a misleading PASS) if the catalogue is empty. The new browser suite contains five named tests (four default + one opt-in service outage). Neither the selected Java count (152) nor the Vitest count (54) includes these Playwright cases. Results, HTML/JUnit reports and screenshots belong to local test artefacts, not to the Git commit.

### Scenario traceability at harness preparation (historical; superseded by final matrix below)

| Gherkin | Relevant executable method(s) / check | Evidence boundary and TASK-TKP-15 next action |
|---|---|---|
| **1** Success | Java `TicketPurchaseAcceptanceTest.purchase_AuthenticatedPassengerApprovedPayment_IssuesOnePersistedTicket`; new Playwright `purchase_AuthenticatedPassengerUi_IssuesOneTicketAndRetainsItAfterNewLogin` | **Observed** Java selected suite and full-stack manual browser/SQL happy path (TKP-14); new automated Playwright case **Not run** |
| **2** Unauthenticated denied | Java `TicketPurchaseEndpointIntegrationTest.anonymousPost_Returns401BeforeGatewayOrWrites`; Playwright `purchase_AnonymousRequest_IsDeniedByRealTicketingSecurity` | Java in prior selected suite; live automated 401 **Not run** |
| **3** Rejection | Java `TicketPurchaseEndpointIntegrationTest.paymentRejected_Returns422AndNoTicket`; `PurchaseRecoveryIntegrationTest.payment_ExplicitRejection_PersistsTerminalWithoutTicket` | Java/Testcontainers exercised with test payment adapter; **no separate Docker REJECT-mode observation** |
| **4** Idempotent retry / concurrency | Java `PurchaseOperationClaimIntegrationTest.concurrentExactRetries_OnlyOneClaimWinsAndAllSharePaymentIdentity`, `TicketPurchaseHttpSimulatorIntegrationTest.realSimulator_HttpPurchaseAndReplay_Return201Then200AndOneTicket`; Playwright `purchase_SameKeyReplayAndConcurrentRequests_ProduceAtMostOneTicketPerOperation` | Prior Java suite passed; live sequential/concurrent HTTP check **Not run** |
| **5** Compensation | Java `PurchaseRecoveryIntegrationTest.saga_IssuanceRejectedReference_ReversalConfirmedNoTicket`, `saga_FailedReversal_KeepsPendingUntilVerifiedThenCompensates` | Java/PostgreSQL test coverage exists; **no live failure-injected Docker proof**; in-memory simulator gate G2 still provisional |
| **6** Ownership | Java `PassengerTicketsIntegrationTest.twoPassengers_EachSeesOnlyOwnedTickets`; Playwright `tickets_TwoRealPassengers_OnlySeeOwnPurchasedTickets` | Prior Java suite passed; live 2-account test **Not run** |
| **7** Unactivated pass | Java `PurchaseIssuanceIntegrationTest.purchase_DailyPass_DoesNotStartValidityOnIssuance`; `PassengerTicketsIntegrationTest.newTimePass_LeavesActivationExpiryAndJourneyCountNull` | Prior Java suite passed; live 24-hour pass requires staff-configured pass fixture, **Not run** |
| **8** Four types | Java `TicketCatalogueIntegrationTest.catalogue_FourConfiguredTypes_ReturnsOrderedPricesAndConditions` and read-only tests | Java uses four **test-only** fares; live developer catalogue contained only a local demo single fare; not proof of four live types |
| **9** Notifications unavailable | Playwright opt-in `purchase_NotificationsUnavailable_DoesNotBlockCompletedPurchase` | **Not run**; must explicitly stop Notifications only in isolated Compose, run the tagged case, then restore Notifications |
| **10** Unknown timeout | Java `PurchaseRecoveryIntegrationTest.payment_UnknownOutcome_PersistsStableIdentityAndNoTicket`, `PaymentAfterApprovalRecoveryIntegrationTest.simulator_TimeoutAfterApproval_ReconciliationCreatesExactlyOneTicket`, `PaymentBeforeProcessingRecoveryIntegrationTest.simulator_TimeoutBeforeProcessing_RemainsUncertainWithoutIssuance` | Prior Testcontainers coverage exists; live simulator restart/reconciliation durability **not proven**, limitations below |
| **11** Application restart durability | Manual Docker restart + SQL and authenticated My Tickets reread (procedure below) | Logout/login previously **PASS**, but **not equivalent** to process restart; full scenario **Not run** |

### Scenario 9 — Safe, opt-in Notifications outage (local development only)

First run the four default Playwright cases and confirm they pass. Then, from repository root, stop **only** the Notifications service, not Core, Ticketing, PostgreSQL, RabbitMQ or Nginx:

```powershell
docker compose stop notifications
cd DEV/frontend
$env:TKP_E2E_NOTIFICATIONS_DOWN = '1'
try {
  npm.cmd run test:e2e -- e2e/ticket-purchase.spec.ts --project=chromium --grep NotificationsUnavailable --reporter=list
} finally {
  Remove-Item Env:TKP_E2E_NOTIFICATIONS_DOWN -ErrorAction SilentlyContinue
  cd ../..
  docker compose start notifications
}
docker compose ps
```

**Evidence gate:** actual 201/COMPLETED with one returned ticket and authenticated retrieval **while Notifications is down**; no manual test success should be recorded unless the Playwright output confirms it. `docker compose start notifications` restores the service without deleting data. If Docker or the test fails, inspect logs and record exact failure before retry.

### Scenario 11 — Restart the Ticketing **application**, preserve PostgreSQL

Use the ticket created in the earlier local browser test (ID `d6e4fb27-3138-41e6-b455-a67fb18e2326`) **only if it still exists in your local database**. Record the before and after output of this **read-only** query:

```powershell
# From repository root; BEFORE restart:
docker exec mjb-postgres psql -U mjb -d ticketing_db -c "SELECT t.id, t.purchase_id, t.state, t.remaining_journeys, p.status, (SELECT COUNT(*) FROM tickets t2 WHERE t2.purchase_id = t.purchase_id) AS tickets_for_purchase FROM tickets t JOIN purchases p ON p.id = t.purchase_id WHERE t.id = 'd6e4fb27-3138-41e6-b455-a67fb18e2326';"
# Restart only the Ticketing application; DO NOT stop/delete PostgreSQL:
docker compose restart ticketing
# Check health, then sign in through the UI and retrieve the SAME ticket ID:
docker compose ps
Invoke-RestMethod http://localhost/api/v1/ticketing/health
# Repeat exactly the SELECT query above and compare result rows and IDs.
```

**Expected, not yet observed:** the same UUID and `COMPRADO`/`COMPLETED`, `tickets_for_purchase=1`, and the same ticket listed after signing in and opening `http://localhost/tickets`. There must be no extra issuance or payment on restart. **Do not run `docker compose down -v`** or clear the PostgreSQL volume. This verifies restart durability of **completed** purchases only; the current simulated payment gateway stores outstanding operation status **in process memory**, so unknown/ambiguous payment recovery after simulator restart remains an explicit **G2 architecture/reliability limit** that cannot be marked PASS by this test.

### Sign-off conditions at harness preparation (historical; outcome below)

- Collect the **actual** new Playwright output, system restart SQL/HTTP evidence and outage logs; record Pass/Fail/Blocked **per scenario** rather than asserting all eleven passed from 152 Java tests.
- Run `mvn -f DEV/services/ticketing/pom.xml -B verify` (not only a selected `-Dtest` subset) in Windows + Docker Desktop with failure evidence retained; source changes after previous suite require a fresh actual verification.
- After running the browser suite, record `npm.cmd run build`, `npm.cmd run lint` and `npm.cmd run test:unit` outcomes if not already independently demonstrated after the TKP-14 wording correction.
- Never upload `playwright-report/`, `test-results/`, `results.xml`, temporary test data or Docker volumes to Git. CI/CD integration and team approval of provisional decisions remain TKP-16 / review gates.


## TASK-TKP-15 — Developer full-stack Playwright run with temporary Node 22 (2026-11-21)

**Observed user screenshot:** Chromium Headless Shell build v1148 and FFMPEG build v1010 installation completed using the repository-local Playwright CLI under temporary Node 22. The subsequent run against the developer running Docker Compose environment reported **4 passed, 1 skipped, 0 failed (6.5s)**. The four passing cases cover UI purchase/issued-ticket retrieval and new-login continuity, unauthenticated rejection, sequential/concurrent idempotency, and separation between two real passenger accounts. The Notifications outage test remained intentionally skipped (opt-in flag not enabled).

Commands, from `DEV/frontend` (PowerShell):

```powershell
npx.cmd --yes --package=node@22 -- node .\node_modules\playwright\cli.js install chromium --only-shell
npx.cmd --yes --package=node@22 -- node .\node_modules\playwright\cli.js test e2e/ticket-purchase.spec.ts --project=chromium --reporter=list
```

The preceding run under the original runtime had 3 API cases pass and the UI case fail before browser launch because `headless_shell.exe` was absent; browser installation repeatedly stalled at 100%. The Node 22 execution completed installation and all four enabled cases. The exact original Node version was not supplied, so the runtime incompatibility is strongly consistent with the observed workaround, not an independently isolated root-cause proof. Node 22 changed the host test runner; the suite still used the existing local Playwright dependency, actual Chromium and real Nginx/Core/Ticketing/PostgreSQL paths, without mocked purchase responses.

**Still pending:** Scenario 9 actual Notifications outage; Scenario 11 Ticketing application restart and same-ticket persisted reread; full Maven verify and outstanding frontend build/lint verification; unresolved simulator restart durability and team review gates. This is local full-stack evidence, not CI or production sign-off.


## TASK-TKP-15 — Scenario 9 developer Notifications outage evidence (2026-11-21)

User screenshot `image(7).png` confirms `docker compose stop notifications` stopped `mjb-notifications`; the opt-in real-stack Playwright case `purchase_NotificationsUnavailable_DoesNotBlockCompletedPurchase` ran with `TKP_E2E_NOTIFICATIONS_DOWN=1` and temporary Node 22, reporting **1 passed (4.9s), 0 failed, 0 skipped**. The test checks Notifications health is unreachable through Nginx (502/503/504), then completes an approved purchase and retrieves its ticket through the authenticated API. **Scenario 9 PASS for this local execution.** The finally block removed the opt-in variable and restarted Notifications. Subsequent Compose output showed the other seven services healthy; Notifications was up for two seconds with `health: starting`, so its final return to healthy remains to be observed. Scenario 11 restart persistence and remaining full checks/CI are still pending.


**Scenario 9 restoration confirmed (2026-11-21):** Subsequent developer screenshot `image(8).png` shows `docker compose ps notifications` reporting `mjb-notifications` **healthy** after about one minute. The outage test is PASS and service restoration is now observed. Cleanup of browser binaries may follow; preserve source, database and test evidence for Scenario 11 and final documentation.


## TASK-TKP-15 — Scenario 11 developer application restart evidence (2026-11-21)

**Observed developer screenshots:** `image(9).png` shows authenticated My Tickets with ticket `84a218d9-e722-4f3b-83c6-ae0ea386e8c1` in Purchased state, 1 remaining journey, no first-validation/expiry timestamps. `image(10).png` shows the same ticket before and after `docker compose restart ticketing` in PostgreSQL: identical ticket and purchase IDs, `COMPRADO`, purchase `COMPLETED`, and `tickets_for_purchase = 1`. Ticketing progressed from `health: starting` at 5 seconds to **healthy** at 16 seconds. PostgreSQL was not restarted or removed. The developer supplied the browser screenshot in response to the instruction to refresh My Tickets after restart.

**Result:** Scenario 11 **PASS for committed-ticket persistence and authenticated reread after Ticketing application restart**. Two cards in the browser have different ticket UUIDs; the queried purchase still owns exactly one ticket. The evidence does not suggest duplicate issuance for that purchase. This is not proof of payment-provider call counts (no provider audit was captured), PostgreSQL-volume deletion survival, or recovery of ambiguous payments whose simulator map was lost on restart.

**Latest local system evidence:** four default Playwright cases passed; the fifth Notifications outage case passed separately, with Notifications restored healthy; completed-ticket restart/SQL/browser reread passed. **Before final TKP-15 handoff:** full Ticketing Maven `verify` and post-wording-change frontend build/lint outputs remain to be supplied, as already listed in the original runbook. Vitest 54/54 is already observed for that wording change and does not require rerun solely for these documentation updates. TKP-16 actual CI/CD and provisional team design reviews remain separate pending gates.


## TASK-TKP-15 — Full local Maven verify observed (2026-11-21 15:57 UTC)

Authoritative developer-supplied `ticketing-mvn-verify.log` (Windows PowerShell UTF-16 output) confirms the unfiltered command `mvn -f DEV/services/ticketing/pom.xml -B verify` completed: **153 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS**, elapsed **01:09 min**, finished **2026-11-21T15:57:54Z**. Surefire lists 20 test classes, including original `TicketPurchaseAcceptanceTest` and the previous selected baseline plus the one-test existing `TicketingApplicationTest`; 153 is the full total, not 153 newly added tests. Java 21.0.9, Spring Boot 3.3.5, PostgreSQL 16.16/Testcontainers, Flyway V1/V2 and Spring Boot JAR repackage observed. This proves the local Ticketing Maven lifecycle, not a live CI run or standalone static-analysis gate. The earlier selected 152-test run remains historical evidence. **Remaining requested local evidence: frontend build and lint after the final wording correction.** No Maven rerun required absent changes/failures.


## TASK-TKP-15 — Final local validation checkpoint (2026-11-21)

**Decision:** Close the local validation increment and prepare the fifth feature commit. The selected complete Scenario 1 is GREEN, real-stack replay/ownership/outage checks and committed-ticket restart durability passed, and all eleven scenarios have explicit evidence/limits below. This is local execution by the developer, not formal team design approval or complete live fault/recovery certification. TKP-16 remains pending.

### Final frontend verification

Developer screenshot `image(20261121-160629).png` shows `npm.cmd run build` executing `tsc -b && vite build`, Vite **6.4.6**, **127 modules transformed**, successful build in **3.11s**. `npm.cmd run lint` then executed `eslint .`, produced no diagnostics, and returned to the PowerShell prompt. Both follow the last TKP-14 validity-label correction and include the applied TKP-15 E2E file. The historical **54/54 Vitest** result remains valid for unchanged production/test code; it was not rerun just for these documentation updates.

```powershell
# From repository root (backend result: 153 tests, BUILD SUCCESS):
mvn -f DEV/services/ticketing/pom.xml -B verify *> .\ticketing-mvn-verify.log
# Frontend commands as observed:
cd DEV/frontend
$env:NODE_OPTIONS = "--no-experimental-webstorage"
npm.cmd run build
npm.cmd run lint
cd ../..
```

### Final scenario matrix — coverage level is explicit

| Scenario | Executable identifiers / check | Final observed result and limit |
|---|---|---|
| **1** Success | Java `TicketPurchaseAcceptanceTest.purchase_AuthenticatedPassengerApprovedPayment_IssuesOnePersistedTicket`; new Playwright `purchase_AuthenticatedPassengerUi_IssuesOneTicketAndRetainsItAfterNewLogin` | **PASS — integration + live UI/API.** Original acceptance test in full Maven verify and Playwright UI purchase/new-login reread passed; SQL persistence independently checked. |
| **2** Unauthenticated denied | Java `TicketPurchaseEndpointIntegrationTest.anonymousPost_Returns401BeforeGatewayOrWrites`; Playwright `purchase_AnonymousRequest_IsDeniedByRealTicketingSecurity` | **PASS — integration + live HTTP.** Anonymous purchase/list were rejected in the real stack; server-side no-write assertions are in Java tests. |
| **3** Rejection | Java `TicketPurchaseEndpointIntegrationTest.paymentRejected_Returns422AndNoTicket`; `PurchaseRecoveryIntegrationTest.payment_ExplicitRejection_PersistsTerminalWithoutTicket` | **PASS — Java/PostgreSQL integration.** Definitive rejection/no issuance covered in full verify; standalone live Docker REJECT-mode run **Not run**. |
| **4** Idempotent retry / concurrency | Java `PurchaseOperationClaimIntegrationTest.concurrentExactRetries_OnlyOneClaimWinsAndAllSharePaymentIdentity`, `TicketPurchaseHttpSimulatorIntegrationTest.realSimulator_HttpPurchaseAndReplay_Return201Then200AndOneTicket`; Playwright `purchase_SameKeyReplayAndConcurrentRequests_ProduceAtMostOneTicketPerOperation` | **PASS — integration + live HTTP.** Same-key replay and concurrent requests passed; one outcome per operation. |
| **5** Compensation | Java `PurchaseRecoveryIntegrationTest.saga_IssuanceRejectedReference_ReversalConfirmedNoTicket`, `saga_FailedReversal_KeepsPendingUntilVerifiedThenCompensates` | **PASS — controlled Java/PostgreSQL compensation tests.** Forced issuance/reversal failures tested; live fault-injected Docker run **Not run**. Cross-restart uncertain-payment recovery remains **Blocked / unresolved G2**. |
| **6** Ownership | Java `PassengerTicketsIntegrationTest.twoPassengers_EachSeesOnlyOwnedTickets`; Playwright `tickets_TwoRealPassengers_OnlySeeOwnPurchasedTickets` | **PASS — integration + live HTTP.** Two actual Core passenger accounts saw only their own purchased tickets. |
| **7** Unactivated pass | Java `PurchaseIssuanceIntegrationTest.purchase_DailyPass_DoesNotStartValidityOnIssuance`; `PassengerTicketsIntegrationTest.newTimePass_LeavesActivationExpiryAndJourneyCountNull` | **PASS — Java/PostgreSQL integration.** Daily pass not activated on issuance. Separate live daily-pass run **Not run** (only demo single fare configured). |
| **8** Four types | Java `TicketCatalogueIntegrationTest.catalogue_FourConfiguredTypes_ReturnsOrderedPricesAndConditions` and read-only tests | **PASS — Java/PostgreSQL integration.** Four configured synthetic test types and read-only catalogue behavior tested. Four-type live runtime catalogue **Not run**; no production fares seeded. |
| **9** Notifications unavailable | Playwright opt-in `purchase_NotificationsUnavailable_DoesNotBlockCompletedPurchase` | **PASS — live outage.** Notifications stopped, outage asserted via gateway, purchase and owned-ticket read passed; service restored healthy. |
| **10** Unknown timeout | Java `PurchaseRecoveryIntegrationTest.payment_UnknownOutcome_PersistsStableIdentityAndNoTicket`, `PaymentAfterApprovalRecoveryIntegrationTest.simulator_TimeoutAfterApproval_ReconciliationCreatesExactlyOneTicket`, `PaymentBeforeProcessingRecoveryIntegrationTest.simulator_TimeoutBeforeProcessing_RemainsUncertainWithoutIssuance` | **PASS — controlled Java/PostgreSQL integration.** Unknown outcome preserves operation identity, no false ticket, lookup-based recovery tested. Live timeout/reconciliation across simulator restart **Not run / unresolved G2**. |
| **11** Application restart durability | Manual Docker restart + SQL and authenticated My Tickets reread (procedure below) | **PASS — local application restart + SQL + authenticated UI.** Same committed ticket and purchase, COMPRADO/COMPLETED, one ticket per purchase; Ticketing healthy. Provider payment-call count was not independently audited. |

### Runtime workaround and evidence preservation

The Chromium installation initially stalled at 100%; the first E2E run had three API cases pass while UI launch failed because `headless_shell.exe` was missing. Running the existing repository-local Playwright CLI under temporary **Node 22** completed Chromium Headless Shell v1148/FFMPEG v1010 installation and then the four enabled E2E cases. This changed the host runner, not the application, assertions, local Playwright version or actual service endpoints. The developer's original exact Node version was not supplied; do not claim a fully isolated root cause from the workaround alone. No npm dependency update was made.

After the separate Notifications outage and restoration, the developer verified restart using ticket `84a218d9-e722-4f3b-83c6-ae0ea386e8c1` (both before and after the actual restart, not only logout/login). The second ticket shown in My Tickets has a different UUID and is not a duplicate of that purchase. Completed-purchase persistence does not prove recovery of pending payments after the simulator loses its in-memory map.

Evidence supplied in this conversation: `image(4).png` initial UI launch failure, `image(5).png` installer stall, `image(6).png` four-case PASS, `image(7).png` outage PASS, `image(8).png` Notifications restored healthy, `image(9).png` authenticated My Tickets, `image(10).png` SQL before/after and Ticketing healthy, `ticketing-mvn-verify.log` full Maven verify, `image(20261121-160629).png` final frontend build/lint. Screenshots/logs remain external validation evidence; do not add generated reports, the Maven log, test credentials or database dumps to the feature commit. The separately reviewed V3 catalogue seed is versioned source, not an export of local purchases or accounts. The earlier commands using the historical ticket ID apply only if that ticket exists; the actual restart evidence above identifies the ticket used at this checkpoint.

### Explicit remaining gates

- **TASK-TKP-16:** actual CI build/test/static-analysis execution, deployable artifact/source/deployed-version traceability and deployed acceptance evidence. A local verify or committed YAML is not proof of these.
- **G2 reliability limit:** in-process payment operations are not durable across simulator restart; background reconciliation defaults off. Controlled rejection/timeout/compensation tests passed, but durable pending-payment recovery still needs an agreed solution and verification.
- **Team design review:** DEC-TKP-01–04 and remaining simulator/catalogue/policy agreements are not silently approved by the developer's successful test runs.
- **Live coverage limits:** live Docker fault injection for rejection/issuance failure/timeouts, four runtime fares and a configured daily pass were not executed at this checkpoint. Integration-level PASS must not be relabeled full-stack PASS.


## PR #9 review — Runtime catalogue seed (2026-11-23)

### Request and delivered scope

Runtime catalogue data must be available for testing and dev. V1 creates the schema and V2 adds recovery metadata; neither supplied runtime ticket types. Prior four-type fixtures ran only in test databases, and the historical `DEMO_SINGLE_1` row existed only in one developer's local volume.

`DEV/services/ticketing/src/main/resources/db/migration/V3__seed_ticket_catalogue.sql` now bootstraps missing catalogue codes:

| Code | Display name | Demo price | Currency | Journey limit | Validity policy |
|---|---|---|---|---|---|
| `SINGLE_JOURNEY` | Demo - Single Journey | 1.00 | EUR | 1 | `PER_JOURNEY` |
| `TEN_JOURNEYS` | Demo - 10 Journeys | 2.00 | EUR | 10 | `PER_JOURNEY` |
| `DAILY_24H` | Demo - Daily Pass (24h) | 3.00 | EUR | NULL | `FIRST_ACCEPTED_VALIDATION` |
| `MONTHLY_PASS` | Demo - Monthly Pass | 4.00 | EUR | NULL | `FIRST_ACCEPTED_VALIDATION` |

These are illustrative amounts already used by the controlled test fixtures, not official fares. New rows are available. Existing same-code rows are left intact, including unavailable types, custom prices/IDs/policies and timestamps. The database's existing UUID default allocates new IDs. Purchases, tickets and the separate historical local demo row are untouched. There is no automatic reactivation, pass activation, expiry calculation or customer/account seeding.

Following the repository's Core seed convention, V3 lives in the existing main Flyway migration directory and runs wherever this application version is deployed, including local/dev; it is not profile-restricted. Deploying an application image containing V3 is necessary. A PR push alone does not update the dev database. Official production catalogue decisions remain a separate concern.

### Test changes and evidence boundary

- The existing fixture SQL clears only the disposable test database's `tickets`, `purchases` and `ticket_types` before loading its original four fixed rows. Existing catalogue/schema assertions are unchanged.
- `TicketingRepositoryIntegrationTest.catalogue_AvailableType_FindsCodeAndPrice` uses the same SQL isolation inside its existing `@DataJpaTest` rollback transaction. Its original exact-list assertion is preserved. Other existing tests and all application Java/React sources remain unchanged.
- New `TicketCatalogueSeedMigrationTest` uses PostgreSQL 16 Testcontainers and per-test schemas, without application test fixtures. New identifiers:
  - `migration_FreshDatabase_SeedsFourAvailableDemoTypesWithoutPurchases`
  - `migration_ExistingV2Catalogue_PreservesConfiguredTypeAndPurchase`
  - `migration_Rerun_DoesNotDuplicateTypesOrResetEditedPrice`
- **Executed by the agent:** the original new Testcontainers test source compiled with Java 21. Its three test bodies passed against actual PostgreSQL **16.16** and Flyway **10.10.0**, using a temporary local-connection harness because Docker is unavailable here. A fourth temporary diagnostic passed after loading the fixture script twice, verifying four rows, original fixture IDs/names and prices. **4/4 diagnostic cases passed; no tests skipped.** The connection-only harness and extra diagnostic are not included in the patch.
- **Initial preparation boundary (superseded by developer results below):** The agent initially could not run Docker/Testcontainers or full Maven in its environment. The later developer run completed the unmodified harness, full Maven verify, Checkstyle/PMD and local seeded-stack API/UI checks. Shared dev deployment and new-commit CI remain pending. Agent diagnostics and developer-run results are recorded separately.
- **Historical evidence, before this seed:** 153 Java tests passed locally; after the rebase 54 frontend tests, build and lint passed. CI Checkstyle 3.3.1 (Google rules) and PMD 3.28.0/7.17.0 finished with BUILD SUCCESS on 2026-11-21. Preserve those outcomes as historical; do not relabel them as V3 execution evidence. The later run below confirms all **156 tests**, including the three new migration cases, actually passed; the earlier 153-test result remains historical.

### Local verification after extracting this patch

Keep Docker Desktop running. From the repository root:

```powershell
mvn -f DEV/services/ticketing/pom.xml -B verify checkstyle:check pmd:check *> .\ticketing-catalogue-seed-verify.log
$LASTEXITCODE
```

Expected: exit 0 and BUILD SUCCESS, with the complete existing test suite plus the three new seed tests executed. Inspect actual counts/failures/skips; do not assume success from the expected count. Send the log before committing if anything fails. No skip flags, rule changes or CI changes are introduced by this patch.

To apply V3 to the local stack, build and start the updated Ticketing service:

```powershell
docker compose up -d --build ticketing
docker compose ps ticketing
```

Wait for Ticketing to be healthy. Do not delete database volumes, edit V1/V2, run Flyway clean or reset migration history. Verify migration history and the public catalogue:

```powershell
docker exec mjb-postgres psql -U mjb -d ticketing_db -c "SELECT version, script, success FROM flyway_schema_history ORDER BY installed_rank;"
(Invoke-RestMethod http://localhost/api/v1/ticketing/ticket-types) | Format-Table code,name,price,journeyLimit
```

Expected: successful V3 history and four newly bootstrapped demo types on an initially empty catalogue. An existing custom same-code type retains its values/availability; an older `DEMO_SINGLE_1` may appear as an additional row. Visit `/tickets/catalogue`, purchase as a passenger and check My Tickets. Running containers must actually contain this source version; merely restarting an older image will not add V3.

For the existing real-stack purchase regression, from `DEV/frontend`:

```powershell
npx.cmd --yes --package=node@22 -- node .\node_modules\playwright\cli.js test e2e/ticket-purchase.spec.ts --project=chromium --reporter=list
```

Expected default suite: four passes and one intentionally skipped Notifications-outage case, assuming all stack prerequisites and Chromium are available. For V3, the initial run passed the three API cases, skipped the outage case and failed before launching the UI browser because Chromium was absent. After installing the local headless shell with Node 22, the UI case passed separately; the full default command was not rerun as a single four-pass execution. For shared dev, deploy the team's traceable image/version containing V3 through the existing process, then confirm the same migration/API/UI outcomes; no deployment is claimed here.

### PR and documentation follow-up

Keep PR #9 and `Refs #6`. The prior RF-023 uncertain-payment/simulator-restart limitation and RF-026 validation ownership notes remain valid; this seed does not resolve them. Replace any current note that says demo catalogue rows still require manual SQL with the V3 bootstrap/deployment instructions above. Staff catalogue administration remains outside this change.

Before the next push, run `git fetch origin` and check whether `origin/main` advanced. If an update/rebase is needed, preserve local changes and resolve it before the final validation/push. Do not reuse the previous rebase's explicit force-with-lease expected hash: the remote branch has already been updated since that backup.


## Catalogue seed validation closure — 2026-11-23

This section records actual developer-supplied terminal/log evidence after applying the seed patch; it supersedes the preparation-only/expected outcomes above. No new source code, migration, assertions, dependencies or infrastructure changes were needed during this closure.

| Check | Observed result | Evidence and limits |
|---|---|---|
| Full Maven verify + Checkstyle + PMD | **PASS** | `ticketing-catalogue-seed-verify.log`: **156 tests, 0 failures, 0 errors, 0 skipped**; JAR packaged; Checkstyle 3.3.1 reports 0 violations; PMD 3.28.0/7.17.0 check completes; BUILD SUCCESS, **01:17 min**, finished **2026-11-23T23:09:43Z**. |
| New seed migration tests | **3/3 PASS** | Actual unmodified `TicketCatalogueSeedMigrationTest` under Testcontainers: fresh V1/V2/V3 bootstrap, V2 upgrade preserving existing catalogue/purchase/ticket/local-demo data, and rerun preserving edited configuration. |
| Existing repository/catalogue/schema/acceptance regressions | **PASS** | Included in the 156-test Maven total with V3 active; no assertions removed and no migration excluded. |
| Local Ticketing image rebuild/start | **PASS** | `docker compose up -d --build ticketing`; Docker build completes; service reports healthy. This is a local image built from working-tree source, not a claim about a CI-promoted image or shared dev. |
| Complete local stack | **8 services healthy** | `docker compose up -d` starts the gateway and other previously stopped services. Initial connection failure on localhost occurred before the gateway was started. |
| Runtime catalogue over Nginx | **PASS** | GET `http://127.0.0.1/api/v1/ticketing/ticket-types` returns DAILY_24H (EUR 3.00), MONTHLY_PASS (EUR 4.00), SINGLE_JOURNEY (EUR 1.00, 1 journey), TEN_JOURNEYS (EUR 2.00, 10 journeys), and preserved DEMO_SINGLE_1 (EUR 2.50, 1 journey). Five total rows are expected for this existing local volume. No direct SQL migration-history output was supplied; this records the observed API catalogue. |
| Real-stack Playwright API regressions | **3 PASS** | Anonymous purchase rejection, same-key replay/concurrency, and two-passenger ticket isolation passed in the initial run. UI failed before test execution because its browser executable was missing; that initial run is not recorded as an all-pass run. |
| Real-stack Playwright UI regression | **1 PASS separately** | Headless shell installed using the existing local Playwright CLI under temporary Node 22. Rerun with `--grep AuthenticatedPassengerUi`: **1 passed (4.3s)**, test body 2.4s; covers purchase, issued ticket, logout and reread after a new login. No code/dependency change was made. |
| Notifications-outage opt-in | **Intentionally skipped in this increment** | Earlier outage validation remains historical; it was not repeated for this catalogue-only change. |
| Shared dev rollout and new-commit CI | **Pending** | The version containing V3 must still be pushed/reviewed and deployed through the existing team process. Local container startup does not prove a shared dev deployment. |

Java acceptance covers the configured seed/upgrade semantics on fresh databases. The runtime API result separately demonstrates the four demo types in an existing development volume while retaining the older local row. Existing same-code prices/availability remain protected by the migration and its upgrade test.

The local verification needed for this catalogue-bootstrap increment is complete. Keep the same PR and branch. Before pushing, fetch origin and check the current main/remote branch state; rebase only when needed, preserving the local changes first. Update the existing PR with the seed migration and these results. Pending review, shared dev rollout and RF-023/RF-026 limits must not be relabeled as complete by this local evidence.
