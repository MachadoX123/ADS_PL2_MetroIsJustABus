# Validation — Ticket Purchase & Issuance

**Branch:** `4-feat-ticket-purchase`
**Phase:** PL7
**Status:** `TASK-TKP-02` implemented; **local configuration/integration tests passed** on 2026-11-15. Linux/CI and direct Docker Compose application startup not yet verified.
**Scope:** This document currently covers only `TASK-TKP-02`. It does not claim implementation of ticket-purchase Scenario 1 (`TASK-TKP-01`) or any business feature.

## Scope and traceability

The configuration work provides Ticketing's PostgreSQL 16 datasource, Flyway/JPA wiring, an isolated Testcontainers test profile, and regression coverage for the existing health endpoint. Three test methods exercise an actual PostgreSQL container rather than H2; they do **not** test ticket purchase or issuance.

| Requirement / scenario | Task | Code location | Test identifier | Observed local result |
|---|---|---|---|---|
| `REQ-TKP-11`; PostgreSQL configuration prerequisite | `TASK-TKP-02` | `DEV/services/ticketing/src/test/java/com/metroisjustabus/ticketing/TicketingPersistenceConfigurationTest.java` | `database_RealPostgres_ConnectsToTicketingDb` | **PASS** — `ticketing_db` / PostgreSQL connection confirmed |
| `REQ-TKP-11`; Flyway startup | `TASK-TKP-02` | Same test class | `flyway_RealPostgres_InitializesMigrationEngine` | **PASS** — Flyway initialized; no business migrations yet |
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
- **Not yet verified:** tests on Linux/teammates' computers, GitHub Actions CI, or remote branch checks; none should be marked passed until their outputs are observed.
- **Not implemented as part of this task:** Flyway `V1__...sql` business migration, JPA ticket entities and repositories, ticket purchase/payment APIs, UI, or Scenario 1 acceptance test. Flyway's `0 migrations` message is expected. `TASK-TKP-03` and `TASK-TKP-01` are separate tasks.
- **Project runtime note:** Ticketing now needs reachable PostgreSQL at application startup due to datasource/Flyway/JPA configuration. Local Testcontainers test credentials are isolated from the existing Docker Compose database; no `.env`, Compose or other service settings were changed here.
- **Team coordination:** The PL6 decisions and review gates remain unresolved where indicated in `review.md` and `tasks.md`. This local infrastructure validation does not approve a purchase cardinality, initial ticket status, simulated payment architecture or JWT contract.

**Result for TASK-TKP-02:** Configuration and tests **passed locally on Windows**. Documented runtime/CI portability checks remain pending; no feature-level acceptance result is claimed.
