# Validation — Ticket Validation

**Branch** `14-feat-ticket-validation`  
**Issue** #14  
**Phase** PL7 — Part 3: Incremental implementation  
**Status** TVL-01 initial failure observed. TASK-TVL-03 passed locally. TASK-TVL-04 client and Core patch are ready for verification.  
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
| REQ-TVL-03, REQ-TVL-04, REQ-TVL-08 / Persistence supporting TVL-01, TVL-05 and TVL-06 | TASK-TVL-03 | `V5__create_ticket_validations.sql`, `TicketValidation.java`, `TicketValidationRepository.java` | `TicketCatalogueSeedMigrationTest.migration_ExistingV3Database_AddsValidationHistoryWithoutChangingIssuedTickets`, `TicketingRepositoryIntegrationTest.validation_AcceptedHistory_RetainsIdentityAndReplayFields`, `TicketingRepositoryIntegrationTest.validation_SameTicketAndOccurrence_RejectsSecondHistoryEntry`, `TicketingRepositoryIntegrationTest.validation_SameOperatorAndKey_RejectsHistoryForDifferentOccurrence` | Pass (targeted suite, 15/15) |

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


### TASK-TVL-03 — Persistence verification

- **Command** `mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=TicketCatalogueSeedMigrationTest,TicketingRepositoryIntegrationTest" test`
- **Result (2026-11-28, 15:05 UTC)** `BUILD SUCCESS`. The targeted run passed 15 tests, with zero failures, errors or skips. `TicketCatalogueSeedMigrationTest` passed 4 and `TicketingRepositoryIntegrationTest` passed 11.
- **Observed evidence** Flyway reached V5 on a clean disposable PostgreSQL database and upgraded a separate V3 schema to V5. The upgrade test checks that catalogue, purchase and issued ticket rows remain unchanged. The duplicate tests triggered SQLSTATE `23505` for both `uq_ticket_validations_ticket_occurrence` and `uq_ticket_validations_operator_key`, as asserted. The suite covers persistence. TVL-01 and the integration with the V4 outbox are still pending.
- **Migration sequencing** The reviewed main has Ticketing migrations through V3. Draft PR #13 supplies V4 for the outbox. Applying V5 first is suitable only for disposable persistence tests. Before upgrading a persistent database, integrate V4 and migrate in order. The V3 catalogue tests are pinned to their own migration. A separate test verifies that the upgrade from V3 preserves existing catalogue, purchase and ticket rows.


### TASK-TVL-04 — Dated occurrence resolution

- **Ticketing command** `mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=CoreTripOccurrenceClientHttpTest,CoreIdentityClientHttpTest" test`
- **Core command, after integrating the PR #13 resolver and the endpoint patch** `mvn -f DEV/services/core/pom.xml -B "-Dtest=TripOccurrenceControllerTest,TripOccupancyIntegrationTest" test`
- **Result** Java 21 parsed the changed Java sources. The Core patch passed an applicability check against a clean reconstruction of the supplied PR #13 Core baseline. Maven was unavailable in this environment. The targeted tests and the real cross-service flow have yet to run.
- **Traceability** `CoreTripOccurrenceClientHttpTest` covers the outbound contract and the Core error cases supporting TVL-07, TVL-09 and TVL-10. `TripOccurrenceControllerTest` covers staff access, date binding and the resolver result. The existing resolver integration suite in PR #13 covers stable identity and departure dates across midnight. The caller-supplied service date policy and Core calendar checks remain as discussed in the PL6 review.

- **Test identifiers** `CoreTripOccurrenceClientHttpTest` (`resolve_KnownTripAndDepartureDate_ForwardsStaffTokenAndCorrelationId`, `resolve_UnknownTrip_MapsCoreNotFoundReason`, `resolve_CoreHttpError_MapsExpectedStatusAndCode`, `resolve_MismatchedServiceDate_RejectsCoreResponse`, `resolve_CoreTimeout_FailsWithServiceUnavailable`) and `TripOccurrenceControllerTest` (`resolve_RepeatedStaffRequest_ReturnsResolverUuidAndDepartureDate`, `resolve_AnonymousRequest_RejectsBeforeCallingResolver`, `resolve_PassengerRequest_RejectsBeforeCallingResolver`, `resolve_InvalidServiceDate_ReturnsBadRequest`, `resolve_UnknownTrip_ReturnsResolverError`).

## AI assistance and human decisions

- **Tool and representative instruction** GPT-6 / Codex derived the TVL-01 integration test from the PL6 scenario. The test uses real Ticketing HTTP handling and PostgreSQL. A local HTTP fixture provides Core identity and occurrence responses.
- **Human decisions** The user supplied the local Maven result for TASK-TVL-02. The test provisionally follows the staff JWT, service date, create response and URI shape proposed in `design.md`. Team approval of those choices is pending. The fixture starts from an issued and eligible ticket, without encoding a numeric journey validity period.
- **Artifact refinements** Linked the acceptance test identifier to the scenario and task, and recorded the local RED result. The history assertion targets the proposed `ticket_validations` schema after the API response has been checked. TASK-TVL-03 introduces that schema through Flyway V5.

## Limitations and reflection

- **Remaining work** Start the incremental implementation and rerun the same test to verify acceptance, history and ticket exhaustion. The simulator and real outbox-to-occupancy path are still pending. Keep any assumptions used by local fixtures visible when reporting later results.
- **Reflection** The PL6 scenario identifies three observable effects of the first slice: the API response, the history record and the updated ticket balance. Treating Core as a controlled boundary in the first test makes those effects reproducible. A real-stack check is needed to show that the same validation reaches the occupancy consumer.
