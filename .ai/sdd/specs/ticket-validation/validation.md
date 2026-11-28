# Validation — Ticket Validation

**Branch** `14-feat-ticket-validation`  
**Issue** #14  
**Phase** PL7 — Part 3: Incremental implementation  
**Status** TVL-01 initial failure observed. TASK-TVL-03 passed locally. TASK-TVL-04 Ticketing client passed locally. Core verification remains pending. The initial TASK-TVL-05 rules passed locally. TASK-TVL-06 passed locally. TASK-TVL-07 passed the targeted local suite and TVL-01 is green.  
**Sources** [Requirements](requirements.md), [design](design.md), [tasks](tasks.md) and [PL6 review](review.md)

## Scope and traceability

**Selected complete scenario** TVL-01 — An authorised validator submits an eligible single-journey ticket for a known dated occurrence. Ticketing reports acceptance, PostgreSQL holds one accepted record with the ticket, occurrence and validation instant, and the ticket has zero journeys remaining and state `ESGOTADO`.

Use an issued ticket known to be eligible at the test clock instant. The scenario can establish acceptance and consumption independently of the open choice about the maximum journey-ticket validity period. For the first Ticketing test, control the Core boundary and keep the API, ticket update and PostgreSQL real. Verify the real occurrence resolution and occupancy path separately with the integrated stack.

| Requirement / scenario | Task | Code location | Test identifier | Final result |
|---|---|---|---|---|
| REQ-TVL-01, REQ-TVL-03, REQ-TVL-05 / TVL-01 | TASK-TVL-02, TASK-TVL-03, TASK-TVL-05–07 | `DEV/services/ticketing/src/test/java/com/metroisjustabus/ticketing/TicketValidationAcceptanceTest.java` | `TicketValidationAcceptanceTest.validate_EligibleSingleJourney_RecordsAcceptanceAndExhaustsTicket` | Pass (HTTP 201, PostgreSQL and staged event) |
| REQ-TVL-02, REQ-TVL-03, REQ-TVL-05 / TVL-02–04 | TASK-TVL-05, TASK-TVL-09 | Ticketing policy and integration tests | `TicketValidationRulesTest` for domain rules. API tests pending. | Rule tests pass (12/12). API coverage pending. |
| REQ-TVL-02, REQ-TVL-04, REQ-TVL-08 / TVL-05–06 | TASK-TVL-03, TASK-TVL-06, TASK-TVL-07, TASK-TVL-09 | Ticketing transaction, idempotency and outbox tests | `TicketValidationTransactionIntegrationTest`, `TicketValidationAcceptanceTest` | Pass for the local replay and duplicate-use checks. |
| REQ-TVL-01, REQ-TVL-02 / TVL-07 | TASK-TVL-04, TASK-TVL-09 | Core occurrence resolution and Ticketing integration tests | Pending | Not run |
| REQ-TVL-06 / TVL-08 | TASK-TVL-08, TASK-TVL-10 | `DEV/tools/validator-simulator/` | `ValidatorSimulatorTest` | HTTP fixture tests pass (6/6 on Windows and in the workspace). Real-stack acceptance and rejection pending. |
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
- **Ticketing result (2026-11-28, 15:16 UTC)** `BUILD SUCCESS`. `CoreTripOccurrenceClientHttpTest` passed 9 cases and `CoreIdentityClientHttpTest` passed 3 cases. Total 12, with zero failures, errors or skips. The tests use a controlled HTTP boundary.
- **Core result** The endpoint patch passed an applicability check against a clean reconstruction of the supplied PR #13 Core baseline. The Core controller and real service-to-service flow have yet to run.
- **Traceability** `CoreTripOccurrenceClientHttpTest` covers the outbound contract and the Core error cases supporting TVL-07, TVL-09 and TVL-10. `TripOccurrenceControllerTest` covers staff access, date binding and the resolver result. The existing resolver integration suite in PR #13 covers stable identity and departure dates across midnight. The caller-supplied service date policy and Core calendar checks remain as discussed in the PL6 review.

- **Test identifiers** `CoreTripOccurrenceClientHttpTest` (`resolve_KnownTripAndDepartureDate_ForwardsStaffTokenAndCorrelationId`, `resolve_UnknownTrip_MapsCoreNotFoundReason`, `resolve_CoreHttpError_MapsExpectedStatusAndCode`, `resolve_MismatchedServiceDate_RejectsCoreResponse`, `resolve_CoreTimeout_FailsWithServiceUnavailable`) and `TripOccurrenceControllerTest` (`resolve_RepeatedStaffRequest_ReturnsResolverUuidAndDepartureDate`, `resolve_AnonymousRequest_RejectsBeforeCallingResolver`, `resolve_PassengerRequest_RejectsBeforeCallingResolver`, `resolve_InvalidServiceDate_ReturnsBadRequest`, `resolve_UnknownTrip_ReturnsResolverError`).

### TASK-TVL-05 — Initial ticket rules

- **Command** `mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=TicketValidationRulesTest" test`
- **Result (2026-11-28, 15:24 UTC)** `BUILD SUCCESS`. Maven compiled the sources and `TicketValidationRulesTest` passed all 12 cases with zero failures, errors or skips (6.865 s total). This run verifies the initial domain rules.
- **Traceability** Unit cases support TVL-01 through TVL-04. They cover the initial and subsequent uses of a daily pass, the inclusive rejection boundary at expiry, journey consumption using the issued balance, and rejection without state changes. The first monthly activation rule and the maximum age of journey tickets remain undecided. The acceptance API has yet to run against these rules.
- **Test identifiers** `TicketValidationRulesTest` (`apply_SingleJourney_ConsumesJourneyAndExhaustsTicket`, `apply_TenJourneyTicket_ConsumesOnePerUseAndKeepsFirstUse`, `apply_LegacyJourneyTicket_UsesItsIssuedJourneyBalance`, `apply_DailyPass_ActivatesFor24HoursAndKeepsOriginalWindow`, `apply_DailyPassAtExpiry_RejectsWithoutChangingWindow`, `apply_JourneyTicketWithStoredExpiry_RejectsAtDeadlineWithoutConsumption`, `apply_TerminalState_RejectsWithReasonAndPreservesTicket`, `apply_ZeroBalance_RejectsWithoutConsumingAnotherJourney`, `apply_MonthlyPassWithWindow_UsesStoredDates`, `apply_UnactivatedMonthlyPass_RequiresAgreedValidityPolicy`).

### TASK-TVL-06 — Atomic acceptance and idempotency

- **Command** `mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=TicketValidationTransactionIntegrationTest,TicketValidationRulesTest" test`
- **Result (2026-11-28, 15:32 UTC)** `BUILD SUCCESS`. The targeted run passed 18 tests with zero failures, errors or skips. `TicketValidationTransactionIntegrationTest` passed six and `TicketValidationRulesTest` passed twelve. Flyway applied all five migrations to a clean disposable PostgreSQL database through V5. The cases exercised the real V4 outbox insert and the transaction rollback on staging failure, with Core resolution controlled by a mock.
- **Traceability** The transaction tests use real PostgreSQL with controlled occurrence resolution at the Core boundary. They exercise accepted history and outbox identity, replay, duplicate use, changed payloads, rollback on a database constraint failure during outbox staging, and concurrent attempts. The HTTP acceptance path still belongs to TASK-TVL-07.
- **Migration sequencing** The bundle contains the original V4 and staging component from draft PR #13. Their Git blob hashes match the supplied draft. Fresh Testcontainers databases can migrate from V3 through V4 and V5. The current increment verifies staging locally once the integration tests run. Publisher and consumer verification remain in the full-stack task.
- **Test identifiers** `TicketValidationTransactionIntegrationTest` (`validate_AcceptedRequest_PersistsOneHistoryAndOutboxEntryAcrossReplay`, `validate_SameOccurrenceWithNewKey_RejectsWithoutAnotherJourney`, `validate_SameOperatorKeyWithChangedRequest_RejectsBeforeCallingCoreAgain`, `validate_OutboxInsertFails_RollsBackTicketAndHistory`, `validate_ConcurrentAttemptsForLastJourney_AcceptsOnlyOneOccurrence`, `validate_ConcurrentSameKeyAcrossTickets_RollsBackLosingAttempt`).

### TASK-TVL-07 — Validation API

- **Command** `mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=TicketValidationAcceptanceTest,TicketValidationTransactionIntegrationTest,TicketValidationRulesTest,TicketingAuthorizationIntegrationTest" test`
- **Result (2026-11-28, 15:42 UTC)** `BUILD SUCCESS`. Maven reported 40 tests passed with zero failures, errors or skips in 38.254 s. `TicketValidationAcceptanceTest` passed 12, `TicketValidationTransactionIntegrationTest` passed 6, `TicketValidationRulesTest` passed 12 and `TicketingAuthorizationIntegrationTest` passed 10.
- **TVL-01 RED to GREEN** The original HTTP 403 failure is retained above. The rerun passed the same HTTP 201 assertion and confirmed exactly one accepted history row, zero remaining journeys, state `ESGOTADO`, and the outbox entry with the matching validation and occurrence IDs.
- **Traceability** TVL-01 retains the initial assertions and checks acceptance, history, exhaustion and the staged outbox entry using PostgreSQL. Further tests check request validation, staff and passenger permissions, unknown tickets, accepted replay, conflicts, expiry and Core occurrence unavailability. The Core HTTP fixture controls identity and occurrence responses. The full-stack event delivery and occupancy checks remain pending.
- **Test identifiers** `TicketValidationAcceptanceTest` (`validate_EligibleSingleJourney_RecordsAcceptanceAndExhaustsTicket`, `validate_SameKeyAndPayload_ReturnsOriginalAcceptance`, `validate_SameKeyAndChangedPayload_ReturnsConflict`, `validate_SameOccurrenceWithNewKey_ReturnsConflict`, `validate_UnknownTicket_ReturnsNotFound`, `validate_InvalidServiceDate_ReturnsBadRequest`, `validate_MissingIdempotencyKey_ReturnsBadRequest`, `validate_AnonymousRequest_ReturnsUnauthorized`, `validate_PassengerRequest_ReturnsForbidden`, `validate_ExpiredTicket_ReturnsReasonAndPreservesJourney`, `validate_CoreOccurrenceUnavailable_ReturnsServiceUnavailableAndPreservesJourney`).

### TASK-TVL-08 — Validator simulator

- **Command** `python3 -m unittest discover -s DEV/tools/validator-simulator -v`
- **Result (2026-11-28)** Six tests passed (3.320 s, `OK`). The tests launch the CLI against a local HTTP server and cover accepted and rejected results, the departure date in the request, transport interruption and same-key retry, a service error, redirect handling and locally rejected dates.
- **Windows local verification (2026-11-28, 15:50 UTC)** `py -3 -m unittest discover -s DEV/tools/validator-simulator -v` reported six tests, `OK` (8.486 s).
- **Real-stack result** Pending. Use the instructions in `DEV/tools/validator-simulator/README.md` once the Core occurrence endpoint is available. The fixture verifies the CLI contract and does not establish real Core or RabbitMQ integration.
- **Test identifiers** `ValidatorSimulatorTest` (`test_cli_acceptedTicket_sendsContractAndDisplaysVerdict`, `test_cli_rejectedTicket_displaysApiReason`, `test_cli_lostResponse_reusesOriginalKeyWhenRetried`, `test_cli_coreUnavailable_preservesKeyForRetry`, `test_cli_redirect_doesNotFollowWithBearerToken`, `test_cli_invalidServiceDate_doesNotSendRequest`).

### TASK-TVL-09 — Failure handling, concurrency and My Tickets

- **Command** `mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=TicketValidationAcceptanceTest,TicketValidationTransactionIntegrationTest,TicketValidationRulesTest,PassengerTicketsIntegrationTest" test`
- **Result** Not run here. Java 21 parsed both updated test files. The shell could not invoke Maven (exit 127). The previously recorded TASK-TVL-07 results do not include these assertions.
- **Traceability** A synchronized replay checks one validation ID, one journey charge and one outbox row (TVL-05). The staging failure test checks that the same key succeeds after a rollback. The My Tickets test checks the existing passenger read API before and after accepted staff validation (RF-024, TVL-01). The targeted suite also exercises the existing expiry, unavailable-Core and concurrent last-journey tests. The Core HTTP responses remain controlled in these tests.
- **Tests added or extended** `TicketValidationAcceptanceTest.validate_PassengerReadsTicketAfterAcceptance_SeesUpdatedBalanceAndState`, `TicketValidationTransactionIntegrationTest.validate_ConcurrentIdenticalRequests_ReturnsSameAcceptanceAndStagesOneEvent` and `TicketValidationTransactionIntegrationTest.validate_OutboxInsertFails_RollsBackTicketAndHistory` (now also checks retry after recovery).

## AI assistance and human decisions

- **Tool and representative instruction** GPT-6 / Codex derived the TVL-01 integration test from the PL6 scenario. The test uses real Ticketing HTTP handling and PostgreSQL. A local HTTP fixture provides Core identity and occurrence responses.
- **Human decisions** The user supplied the local Maven result for TASK-TVL-02. The test provisionally follows the staff JWT, service date, create response and URI shape proposed in `design.md`. Team approval of those choices is pending. The fixture starts from an issued and eligible ticket, without encoding a numeric journey validity period.
- **Artifact refinements** Linked the acceptance test identifier to the scenario and task, and recorded the local RED result. The history assertion targets the proposed `ticket_validations` schema after the API response has been checked. TASK-TVL-03 introduces that schema through Flyway V5.

## Limitations and reflection

- **Remaining work** Start the incremental implementation and rerun the same test to verify acceptance, history and ticket exhaustion. The simulator and real outbox-to-occupancy path are still pending. Keep any assumptions used by local fixtures visible when reporting later results.
- **Reflection** The PL6 scenario identifies three observable effects of the first slice: the API response, the history record and the updated ticket balance. Treating Core as a controlled boundary in the first test makes those effects reproducible. A real-stack check is needed to show that the same validation reaches the occupancy consumer.
