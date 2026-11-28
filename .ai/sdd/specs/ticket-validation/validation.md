# Validation — Ticket Validation

**Branch** `14-feat-ticket-validation`  
**Issue** #14  
**Phase** PL7 — Part 2: Test-first baseline  
**Status** TVL-01 initial failure observed. The post-implementation run is pending.  
**Sources** [Requirements](requirements.md), [design](design.md), [tasks](tasks.md) and [PL6 review](review.md)

## Scope and traceability

**Selected complete scenario** TVL-01 — An authorised validator submits an eligible single-journey ticket for a known dated occurrence. Ticketing reports acceptance, PostgreSQL holds one accepted record with the ticket, occurrence and validation instant, and the ticket has zero journeys remaining and state `ESGOTADO`.

Use an issued ticket known to be eligible at the test clock instant. The scenario can establish acceptance and consumption independently of the open choice about the maximum journey-ticket validity period. For the first Ticketing test, control the Core boundary and keep the API, ticket update and PostgreSQL real. Verify the real occurrence resolution and occupancy path separately with the integrated stack.

| Requirement / scenario | Task | Code location | Test identifier | Final result |
|---|---|---|---|---|
| REQ-TVL-01, REQ-TVL-03, REQ-TVL-05 / TVL-01 | TASK-TVL-02, TASK-TVL-03, TASK-TVL-05–07 | `DEV/services/ticketing/src/test/java/com/metroisjustabus/ticketing/TicketValidationAcceptanceTest.java` | `TicketValidationAcceptanceTest.validate_EligibleSingleJourney_RecordsAcceptanceAndExhaustsTicket` | Pending (initial RED recorded) |
| REQ-TVL-02, REQ-TVL-03, REQ-TVL-05 / TVL-02–04 | TASK-TVL-05, TASK-TVL-09 | Ticketing policy and integration tests | Pending | Not run |
| REQ-TVL-02, REQ-TVL-04, REQ-TVL-08 / TVL-05–06 | TASK-TVL-03, TASK-TVL-06, TASK-TVL-07, TASK-TVL-09 | Ticketing transaction, idempotency and outbox tests | Pending | Not run |
| REQ-TVL-01, REQ-TVL-02 / TVL-07 | TASK-TVL-04, TASK-TVL-09 | Core occurrence resolution and Ticketing integration tests | Pending | Not run |
| REQ-TVL-06 / TVL-08 | TASK-TVL-08, TASK-TVL-10 | Validator simulator against the HTTP API | Pending | Not run |
| REQ-TVL-07 / TVL-09 | TASK-TVL-04, TASK-TVL-07, TASK-TVL-09 | Ticketing integration test with occurrence resolution unavailable | Pending | Not run |
| REQ-TVL-01, REQ-TVL-04, REQ-TVL-08 / TVL-10–11 | TASK-TVL-10, TASK-TVL-11 | Docker Compose with the validation API, Ticketing outbox, RabbitMQ and Core occupancy | Pending | Not run |

The TVL-01 identifier matches the test source and TASK-TVL-02. Add the other identifiers as their tests are written.

## Execution evidence

**Working directory and prerequisites** Use the repository root for the commands below. Ticketing uses Java 21, Maven and Docker with PostgreSQL Testcontainers. The full-stack check also uses the existing Compose setup and the PR #13 integration baseline.

| Baseline item | Observed in the supplied sources |
|---|---|
| Ticketing test harness | `TicketPurchaseAcceptanceTest.java` uses Spring Boot, MockMvc and PostgreSQL 16 Testcontainers. The Ticketing POM declares the existing Java test dependencies. |
| Local stack and gateway | `docker-compose.yml` defines PostgreSQL, RabbitMQ, Core, Ticketing and Nginx. `docker/nginx/nginx.conf` already routes the Ticketing and Core API prefixes. |
| CI and dev checks | `.github/workflows/ci.yml` runs Maven verify for Ticketing. `.github/workflows/cd-dev.yml` already checks dev services and runs Playwright. |
| Validation dependencies | The reviewed main already contains ticket issuance and ticket state data. The supplied draft #13 contains the dated occurrence resolver and accepted-validation outbox. The draft is the source for those integration contracts. |
| Execution environment | Local run on Windows with Java 21.0.9 and Docker Desktop. Testcontainers started PostgreSQL 16.16. Flyway applied all three existing Ticketing migrations through V3. |

- **Initial command** `mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=TicketValidationAcceptanceTest" test`
  **Result (2026-11-28, 14:50 UTC)** Maven compiled the test sources and ran one test. The validation request returned `403 FORBIDDEN` with `Insufficient permissions`. The test expected `201`. This matches the baseline security rule for the unregistered validation route. The assertion stopped execution before the history and final ticket-state checks.

  ```text
  java.lang.AssertionError: Status expected:<201> but was:<403>
  Tests run: 1, Failures: 1, Errors: 0, Skipped: 0
  BUILD FAILURE
  ```

- **Final commands** Rerun the same targeted command after implementing TVL-01, then run `mvn -f DEV/services/ticketing/pom.xml -B verify`. Record the exact full-stack command during TASK-TVL-10 when its test exists.
  **Result** Not run. The full-stack result needs a real API validation and an observed occupancy increment. Record broker outage and recovery evidence separately if that review recommendation is adopted.

## AI assistance and human decisions

- **Tool and representative instruction** GPT-6 / Codex derived the TVL-01 integration test from the PL6 scenario. The test uses real Ticketing HTTP handling and PostgreSQL. A local HTTP fixture provides Core identity and occurrence responses.
- **Human decisions** The user supplied the local Maven result for TASK-TVL-02. The test provisionally follows the staff JWT, service date, create response and URI shape proposed in `design.md`. Team approval of those choices is pending. The fixture starts from an issued and eligible ticket, without encoding a numeric journey validity period.
- **Artifact refinements** Linked the acceptance test identifier to the scenario and task, and recorded the local RED result. The history assertion targets the proposed `ticket_validations` schema after the API response has been checked. Flyway will supply that schema during implementation.

## Limitations and reflection

- **Remaining work** Start the incremental implementation and rerun the same test to verify acceptance, history and ticket exhaustion. The simulator and real outbox-to-occupancy path are still pending. Keep any assumptions used by local fixtures visible when reporting later results.
- **Reflection** The PL6 scenario identifies three observable effects of the first slice: the API response, the history record and the updated ticket balance. Treating Core as a controlled boundary in the first test makes those effects reproducible. A real-stack check is needed to show that the same validation reaches the occupancy consumer.
