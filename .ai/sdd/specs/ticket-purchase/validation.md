# Validation — Ticket Purchase & Issuance

**Branch:** `4-feat-ticket-purchase`
**Phase:** PL7
**Status (latest developer verification, 2026-11-21 01:46 UTC):** `TASK-TKP-02` through `TASK-TKP-11` passed the **selected local** regression/integration checks, culminating in **117/117 tests**, `Failures: 0`, `Errors: 0`, `Skipped: 0`, `BUILD SUCCESS` (20 new TASK-TKP-11 methods + 97 earlier methods). `TASK-TKP-01` has a historical test-first **RED** (404 instead of 201) and has **not** been rerun with the current purchase controller; its owned-ticket GET still awaits TASK-TKP-13. Real Core login/logout→Ticketing, deployed Compose runtime, full current `mvn verify`, Saga/reconciliation, and post-change CI remain unverified.
**Scope:** Chronological record of the initial `TASK-TKP-01` RED, subsequent local selected results for `TASK-TKP-02`–`TASK-TKP-11`, and historical failures/corrections. Earlier sections retain their **at-the-time preparation/checkpoint** language; the latest observed selected total is **117**, not the sum of overlapping runs. The selected HTTP tests demonstrate purchase/issuance in a local test context (with Core stubbed), **not** full original Scenario 1 acceptance, live Core revocation, deployed service integration or production-ready Saga recovery.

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
