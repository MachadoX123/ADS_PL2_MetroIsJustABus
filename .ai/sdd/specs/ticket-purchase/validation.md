# Validation — Ticket Purchase & Issuance

**Branch:** `4-feat-ticket-purchase`
**Phase:** PL7
**Status:** `TASK-TKP-01` **behavioral RED observed** (1 test: expected 201, received 404); `TASK-TKP-02` **passed locally** and its earlier Ticketing GitHub Actions job was green; `TASK-TKP-03` **passed locally** (10/10 selected tests); `TASK-TKP-04` **passed locally** (18/18 selected tests after the `CHAR(3)` mapping correction); `TASK-TKP-05` **passed locally** (33/33 selected tests, including 15 new security tests). All current evidence dated 2026-11-15/20. Full purchase Scenario 1, real Core login/logout→Ticketing, deployed Compose runtime and CI after the current uncommitted changes remain unverified.
**Scope:** Records actual `TASK-TKP-01` initial RED, `TASK-TKP-02/03/04/05` selected local test results and historical failures/fixes. The selected runs overlap; **33 is the latest selected total, not 33 + 18 + 10 distinct tests**. No successful ticket purchase, end-to-end payment behavior or live Core revocation test is claimed.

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
- **Historical TASK-TKP-02 scope (2026-11-15):** This task did not implement the then-future Flyway V1 business migration, JPA ticket entities, purchase/payment APIs, UI, or Scenario 1 acceptance test. The `0 migrations` output was correct **at that checkpoint**; V1, JPA and the acceptance RED test were added and tested in subsequent tasks. Purchase/payment APIs and UI are **still not implemented**.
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

**Acceptance gate:** The initial behavioral RED is **recorded and satisfied**. The end-to-end scenario is **still failing by design**; its purchase/payment/persistence assertions must pass in later implementation tasks before claiming integrated acceptance. `TASK-TKP-03` supplies the real schema; the purchase/payment/API tasks follow.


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
