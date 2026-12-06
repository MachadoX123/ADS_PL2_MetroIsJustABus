# Validation — Ticket Validation

**Branch** `14-feat-ticket-validation`  
**Issue** #14  
**Phase** PL7 — Parts 4 and 5: System verification and evidence\
**Status** The TVL-01 RED-to-GREEN result, targeted Ticketing tests and Windows Compose pass are recorded below. Full Ticketing Maven verification, static analysis, frontend regression checks and the simulator suite passed on the earlier baseline. The user reported green GitHub checks before the validity follow-up. The validity follow-up passed local Ticketing verification. The PR #15 integration rereun passed Ticketing Maven verification and live Compose. The browser regression, updated PR checks and Core Maven verification remain pending.\
**Sources** [Requirements](requirements.md), [design](design.md), [tasks](tasks.md) and [PL6 review](review.md)

## Scope and traceability

**Selected complete scenario** TVL-01 — An authorised validator submits an eligible single-journey ticket for a known dated occurrence. Ticketing reports acceptance, PostgreSQL holds one accepted record with the ticket, occurrence and validation instant, and the ticket has zero journeys remaining and state `ESGOTADO`.

Use an issued ticket known to be eligible at the test clock instant. The scenario can establish acceptance and consumption independently of the open choice about the maximum journey-ticket validity period. For the first Ticketing test, control the Core boundary and keep the API, ticket update and PostgreSQL real. Verify the real occurrence resolution and occupancy path separately with the integrated stack.

| Requirement / scenario | Task | Test identifier | Observed result |
|---|---|---|---|
| REQ-TVL-01, REQ-TVL-03, REQ-TVL-05 / TVL-01 | TASK-TVL-02, TASK-TVL-03, TASK-TVL-05–07, TASK-TVL-10 | `TicketValidationAcceptanceTest.validate_EligibleSingleJourney_RecordsAcceptanceAndExhaustsTicket` and the first acceptance in `tvl10_validation_occupancy.py` | **Pass.** HTTP 201, one PostgreSQL validation record and staged event, exhausted ticket. The Compose run also checked its passenger API representation. |
| REQ-TVL-05 / TVL-02 | TASK-TVL-05, TASK-TVL-09 | `TicketValidationRulesTest.apply_TenJourneyTicket_ConsumesOnePerUseAndKeepsFirstUse` | **Pass at the domain layer.** First use leaves nine journeys and state `ATIVO`. |
| REQ-TVL-05 / TVL-03 | TASK-TVL-05, TASK-TVL-09 | `TicketValidationRulesTest.apply_DailyPass_ActivatesFor24HoursAndKeepsOriginalWindow`, `apply_DailyPassAtExpiry_RejectsWithoutChangingWindow` | **Pass at the domain layer.** The first use opens a 24-hour window, reuse preserves it, and the expiry boundary is inclusive for rejection. |
| REQ-TVL-02, REQ-TVL-03 / TVL-04 | TASK-TVL-05, TASK-TVL-07, TASK-TVL-09 | `TicketValidationRulesTest.apply_TerminalState_RejectsWithReasonAndPreservesTicket`, `apply_DailyPassAtExpiry_RejectsWithoutChangingWindow`, `apply_JourneyTicketWithStoredExpiry_RejectsAtDeadlineWithoutConsumption`, `apply_ZeroBalance_RejectsWithoutConsumingAnotherJourney`, `TicketValidationAcceptanceTest.validate_ExpiredTicket_ReturnsReasonAndPreservesJourney` | **Partial.** Domain rejections passed for cancelled, expired, exhausted, past the stored validity deadline and zero balance. HTTP expiry rejection preserved the ticket and validation history. Full HTTP and outbox assertions for the entire outline remain pending. |
| REQ-TVL-04, REQ-TVL-08 / TVL-05 | TASK-TVL-03, TASK-TVL-06, TASK-TVL-07, TASK-TVL-09 | `TicketValidationTransactionIntegrationTest.validate_AcceptedRequest_PersistsOneHistoryAndOutboxEntryAcrossReplay`, `validate_ConcurrentIdenticalRequests_ReturnsSameAcceptanceAndStagesOneEvent` | **Pass.** Sequential and concurrent replay retain one accepted validation, one event and one journey debit. |
| REQ-TVL-02, REQ-TVL-04 / TVL-06 | TASK-TVL-06, TASK-TVL-07, TASK-TVL-09 | `TicketValidationTransactionIntegrationTest.validate_SameOccurrenceWithNewKey_RejectsWithoutAnotherJourney`, `TicketValidationAcceptanceTest.validate_SameOccurrenceWithNewKey_ReturnsConflict` | **Pass.** The fresh key does not permit another validation or debit on the same occurrence. |
| REQ-TVL-01, REQ-TVL-02 / TVL-07 | TASK-TVL-04, TASK-TVL-09 | `CoreTripOccurrenceClientHttpTest.resolve_KnownTripAndDepartureDate_ForwardsStaffTokenAndCorrelationId`, `resolve_MismatchedServiceDate_RejectsCoreResponse` and the PR #13 Core case `resolveOrCreateOccurrence_tripCrossingMidnight_keepsTheExplicitDepartureDate` | **Partial.** Ticketing's service-date forwarding and response check passed. The draft reports a passing Core resolver test. The full post-midnight repeat attempt remains pending. |
| REQ-TVL-06 / TVL-08 | TASK-TVL-08, TASK-TVL-10 | `ValidatorSimulatorTest` and the acceptance and rejection calls in `tvl10_validation_occupancy.py` | **Pass.** Six CLI fixture tests passed. The CLI also displayed real HTTP acceptance and the reason for rejecting repeat use on the same occurrence. |
| REQ-TVL-07 / TVL-09 | TASK-TVL-04, TASK-TVL-07, TASK-TVL-09 | `TicketValidationAcceptanceTest.validate_CoreOccurrenceUnavailable_ReturnsServiceUnavailableAndPreservesJourney` | **Partial.** The HTTP 503, unchanged balance and unchanged validation history passed with a controlled Core failure. Outbox absence and a live Core outage were not independently checked for this case. |
| REQ-TVL-04, REQ-TVL-08 / TVL-10 | TASK-TVL-10 | `tvl10_validation_occupancy.py`, first acceptance, replay and republish | **Pass on the integrated Compose stack.** Real acceptance moves occupancy from zero to one. Same-key replay and event republishing preserve the count of one. |
| REQ-TVL-01, REQ-TVL-08 / TVL-11 | TASK-TVL-10 | `tvl10_validation_occupancy.py`, full trip and broker recovery | **Pass on the integrated Compose stack.** A second ticket is accepted while the trip is full and the broker is paused. After recovery, occupancy moves from one to two once and the trip stays full. |
| REQ-TVL-01, REQ-TVL-03, REQ-TVL-04, REQ-TVL-08 / TVL-13 | TASK-TVL-04, TASK-TVL-06, TASK-TVL-10 | `TripOccurrenceControllerTest.resolve_summerTripAcrossMidnight_returnsTimetableInstantsAndKeepsDepartureDate`, `resolve_tripWithoutStopTimes_rejectsWithoutCreatingOccurrence`, `CoreTripOccurrenceClientHttpTest.resolve_MissingOrReversedTimetable_RejectsCoreResponse`, `TicketValidationTransactionIntegrationTest.validate_InsideInclusiveTripWindow_Accepts`, `validate_OutsideTripWindow_RejectsWithoutWrites`, `validate_AcceptedRequest_PersistsOneHistoryAndOutboxEntryAcrossReplay`, and the early and late simulator attempts in `tvl10_validation_occupancy.py` | **Pass in targeted tests and live HTTP.** Compose rerun pending. |
| REQ-TVL-03, REQ-TVL-04, REQ-TVL-08 / Persistence supporting TVL-01, TVL-05 and TVL-06 | TASK-TVL-03 | `TicketCatalogueSeedMigrationTest.migration_ExistingV3Database_AddsValidationHistoryWithoutChangingIssuedTickets` and `TicketingRepositoryIntegrationTest` history and uniqueness checks | **Pass.** All 15 cases in the targeted persistence suite passed. |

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

- **Final targeted commands and results** The GREEN run is recorded under TASK-TVL-07. The full Compose run is recorded under TASK-TVL-10. The repository's full regression commands and pending PR checks are listed under TASK-TVL-11.

### TASK-TVL-03 — Persistence verification

- **Command** `mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=TicketCatalogueSeedMigrationTest,TicketingRepositoryIntegrationTest" test`
- **Result (2026-11-28, 15:05 UTC)** `BUILD SUCCESS`. The targeted run passed 15 tests, with zero failures, errors or skips. `TicketCatalogueSeedMigrationTest` passed 4 and `TicketingRepositoryIntegrationTest` passed 11.
- **Observed evidence** Flyway reached V5 on a clean disposable PostgreSQL database and upgraded a separate V3 schema to V5. The upgrade test checks that catalogue, purchase and issued ticket rows remain unchanged. The duplicate tests triggered SQLSTATE `23505` for both `uq_ticket_validations_ticket_occurrence` and `uq_ticket_validations_operator_key`, as asserted. The suite covers persistence. TVL-01 and integration with the V4 outbox were verified in later increments (TASK-TVL-06 and TASK-TVL-07).
- **Migration sequencing** The reviewed main has Ticketing migrations through V3. Draft PR #13 supplies V4 for the outbox. Applying V5 first is suitable only for disposable persistence tests. Before upgrading a persistent database, integrate V4 and migrate in order. The V3 catalogue tests are pinned to their own migration. A separate test verifies that the upgrade from V3 preserves existing catalogue, purchase and ticket rows.


### TASK-TVL-04 — Dated occurrence resolution

- **Ticketing command** `mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=CoreTripOccurrenceClientHttpTest,CoreIdentityClientHttpTest" test`
- **Core command, after integrating the PR #13 resolver and the endpoint patch** `mvn -f DEV/services/core/pom.xml -B "-Dtest=TripOccurrenceControllerTest,TripOccupancyIntegrationTest" test`
- **Ticketing result (2026-11-28, 15:16 UTC)** `BUILD SUCCESS`. `CoreTripOccurrenceClientHttpTest` passed 9 cases and `CoreIdentityClientHttpTest` passed 3 cases. Total 12, with zero failures, errors or skips. The tests use a controlled HTTP boundary.
- **Core result** The patch passed its applicability check. The real endpoint resolved the dated occurrence in the TASK-TVL-10 Compose run. The separate Core Maven command above and the full post-midnight acceptance scenario remain pending.
- **Traceability** `CoreTripOccurrenceClientHttpTest` covers the outbound contract and the Core error cases supporting TVL-07, TVL-09 and TVL-10. `TripOccurrenceControllerTest` covers staff access, date binding and the resolver result. The existing resolver integration suite in PR #13 covers stable identity and departure dates across midnight. The caller-supplied service date policy and Core calendar checks remain as discussed in the PL6 review.

- **Test identifiers** `CoreTripOccurrenceClientHttpTest` (`resolve_KnownTripAndDepartureDate_ForwardsStaffTokenAndCorrelationId`, `resolve_UnknownTrip_MapsCoreNotFoundReason`, `resolve_CoreHttpError_MapsExpectedStatusAndCode`, `resolve_MismatchedServiceDate_RejectsCoreResponse`, `resolve_CoreTimeout_FailsWithServiceUnavailable`) and `TripOccurrenceControllerTest` (`resolve_RepeatedStaffRequest_ReturnsResolverUuidAndDepartureDate`, `resolve_AnonymousRequest_RejectsBeforeCallingResolver`, `resolve_PassengerRequest_RejectsBeforeCallingResolver`, `resolve_InvalidServiceDate_ReturnsBadRequest`, `resolve_UnknownTrip_ReturnsResolverError`).

### TASK-TVL-05 — Initial ticket rules

- **Command** `mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=TicketValidationRulesTest" test`
- **Result (2026-11-28, 15:24 UTC)** `BUILD SUCCESS`. Maven compiled the sources and `TicketValidationRulesTest` passed all 12 cases with zero failures, errors or skips (6.865 s total). This run verifies the initial domain rules.
- **Traceability** Unit cases support TVL-01 through TVL-04. They cover the initial and subsequent uses of a daily pass, the inclusive rejection boundary at expiry, journey consumption using the issued balance, and rejection without state changes. At that checkpoint, the first monthly activation rule and the maximum age of journey tickets were undecided. The acceptance API was subsequently verified in TASK-TVL-07.
- **Test identifiers** `TicketValidationRulesTest` (`apply_SingleJourney_ConsumesJourneyAndExhaustsTicket`, `apply_TenJourneyTicket_ConsumesOnePerUseAndKeepsFirstUse`, `apply_LegacyJourneyTicket_UsesItsIssuedJourneyBalance`, `apply_DailyPass_ActivatesFor24HoursAndKeepsOriginalWindow`, `apply_DailyPassAtExpiry_RejectsWithoutChangingWindow`, `apply_JourneyTicketWithStoredExpiry_RejectsAtDeadlineWithoutConsumption`, `apply_TerminalState_RejectsWithReasonAndPreservesTicket`, `apply_ZeroBalance_RejectsWithoutConsumingAnotherJourney`, `apply_MonthlyPassWithWindow_UsesStoredDates`, `apply_UnactivatedMonthlyPass_RequiresAgreedValidityPolicy`).

### TASK-TVL-06 — Atomic acceptance and idempotency

- **Command** `mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=TicketValidationTransactionIntegrationTest,TicketValidationRulesTest" test`
- **Result (2026-11-28, 15:32 UTC)** `BUILD SUCCESS`. The targeted run passed 18 tests with zero failures, errors or skips. `TicketValidationTransactionIntegrationTest` passed six and `TicketValidationRulesTest` passed twelve. Flyway applied all five migrations to a clean disposable PostgreSQL database through V5. The cases exercised the real V4 outbox insert and the transaction rollback on staging failure, with Core resolution controlled by a mock.
- **Traceability** The transaction tests use real PostgreSQL with controlled occurrence resolution at the Core boundary. They exercise accepted history and outbox identity, replay, duplicate use, changed payloads, rollback on a database constraint failure during outbox staging, and concurrent attempts. The HTTP acceptance path still belongs to TASK-TVL-07.
- **Migration sequencing** The TASK-TVL-06 bundle initially contained the original V4 and staging component from draft PR #13, with Git blob hashes matching the supplied draft. Fresh Testcontainers databases can migrate from V3 through V4 and V5. The local transaction tests verified staging. Publisher and consumer verification is recorded in TASK-TVL-10. In TASK-TVL-11 the staging component was adjusted to satisfy PMD `CheckResultSet` without changing its behaviour or contract; V4 was not changed.
- **Test identifiers** `TicketValidationTransactionIntegrationTest` (`validate_AcceptedRequest_PersistsOneHistoryAndOutboxEntryAcrossReplay`, `validate_SameOccurrenceWithNewKey_RejectsWithoutAnotherJourney`, `validate_SameOperatorKeyWithChangedRequest_RejectsBeforeCallingCoreAgain`, `validate_OutboxInsertFails_RollsBackTicketAndHistory`, `validate_ConcurrentAttemptsForLastJourney_AcceptsOnlyOneOccurrence`, `validate_ConcurrentSameKeyAcrossTickets_RollsBackLosingAttempt`).

### TASK-TVL-07 — Validation API

- **Command** `mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=TicketValidationAcceptanceTest,TicketValidationTransactionIntegrationTest,TicketValidationRulesTest,TicketingAuthorizationIntegrationTest" test`
- **Result (2026-11-28, 15:42 UTC)** `BUILD SUCCESS`. Maven reported 40 tests passed with zero failures, errors or skips in 38.254 s. `TicketValidationAcceptanceTest` passed 12, `TicketValidationTransactionIntegrationTest` passed 6, `TicketValidationRulesTest` passed 12 and `TicketingAuthorizationIntegrationTest` passed 10.
- **TVL-01 RED to GREEN** The original HTTP 403 failure is retained above. The rerun passed the same HTTP 201 assertion and confirmed exactly one accepted history row, zero remaining journeys, state `ESGOTADO`, and the outbox entry with the matching validation and occurrence IDs.
- **Traceability** TVL-01 retains the initial assertions and checks acceptance, history, exhaustion and the staged outbox entry using PostgreSQL. Further tests check request validation, staff and passenger permissions, unknown tickets, accepted replay, conflicts, expiry and Core occurrence unavailability. The Core HTTP fixture controls identity and occurrence responses. The full-stack event delivery and occupancy checks are recorded in TASK-TVL-10.
- **Test identifiers** `TicketValidationAcceptanceTest` (`validate_EligibleSingleJourney_RecordsAcceptanceAndExhaustsTicket`, `validate_SameKeyAndPayload_ReturnsOriginalAcceptance`, `validate_SameKeyAndChangedPayload_ReturnsConflict`, `validate_SameOccurrenceWithNewKey_ReturnsConflict`, `validate_UnknownTicket_ReturnsNotFound`, `validate_InvalidServiceDate_ReturnsBadRequest`, `validate_MissingIdempotencyKey_ReturnsBadRequest`, `validate_AnonymousRequest_ReturnsUnauthorized`, `validate_PassengerRequest_ReturnsForbidden`, `validate_ExpiredTicket_ReturnsReasonAndPreservesJourney`, `validate_CoreOccurrenceUnavailable_ReturnsServiceUnavailableAndPreservesJourney`).

### TASK-TVL-08 — Validator simulator

- **Command** `python3 -m unittest discover -s DEV/tools/validator-simulator -v`
- **Result (2026-11-28)** Six tests passed (3.320 s, `OK`). The tests launch the CLI against a local HTTP server and cover accepted and rejected results, the departure date in the request, transport interruption and same-key retry, a service error, redirect handling and locally rejected dates.
- **Windows local verification (2026-11-28, 15:50 UTC)** `py -3 -m unittest discover -s DEV/tools/validator-simulator -v` reported six tests, `OK` (8.486 s).
- **Real-stack result** TASK-TVL-10 verified both acceptance and rejection through the CLI against the real API. The CLI usage guide is `DEV/tools/validator-simulator/README.md`.
- **Test identifiers** `ValidatorSimulatorTest` (`test_cli_acceptedTicket_sendsContractAndDisplaysVerdict`, `test_cli_rejectedTicket_displaysApiReason`, `test_cli_lostResponse_reusesOriginalKeyWhenRetried`, `test_cli_coreUnavailable_preservesKeyForRetry`, `test_cli_redirect_doesNotFollowWithBearerToken`, `test_cli_invalidServiceDate_doesNotSendRequest`).

### TASK-TVL-09 — Failure handling, concurrency and My Tickets

- **Command** `mvn -f DEV/services/ticketing/pom.xml -B "-Dtest=TicketValidationAcceptanceTest,TicketValidationTransactionIntegrationTest,TicketValidationRulesTest,PassengerTicketsIntegrationTest" test`
- **Result (2026-11-28, 15:55 UTC)** `BUILD SUCCESS`. Maven reported 46 passed tests with zero failures, errors or skips (38.971 s). `TicketValidationAcceptanceTest` passed 13, `TicketValidationTransactionIntegrationTest` passed 7, `TicketValidationRulesTest` passed 12 and `PassengerTicketsIntegrationTest` passed 14.
- **Observed regressions** Concurrent identical requests returned the same accepted validation with one charge and one staged event. Retrying with the original key after a real PostgreSQL staging failure succeeded. The passenger read response reflected the accepted validation, including zero journeys, state `ESGOTADO` and the validation timestamp.
- **Traceability** A synchronized replay checks one validation ID, one journey charge and one outbox row (TVL-05). The staging failure test checks that the same key succeeds after a rollback. The My Tickets test checks the existing passenger read API before and after accepted staff validation (RF-024, TVL-01). The targeted suite also exercises the existing expiry, unavailable-Core and concurrent last-journey tests. The Core HTTP responses remain controlled in these tests.
- **Tests added or extended** `TicketValidationAcceptanceTest.validate_PassengerReadsTicketAfterAcceptance_SeesUpdatedBalanceAndState`, `TicketValidationTransactionIntegrationTest.validate_ConcurrentIdenticalRequests_ReturnsSameAcceptanceAndStagesOneEvent` and `TicketValidationTransactionIntegrationTest.validate_OutboxInsertFails_RollsBackTicketAndHistory` (now also checks retry after recovery).

### TASK-TVL-10 — End-to-end validation and occupancy

- **Baseline** Windows Docker Desktop, feature commit `05ef8f5` and the supplied PR #13 runtime code with the TASK-TVL-04 Core occurrence endpoint applied to a detached worktree. The Compose override uses the base stack with separate project resources and a loopback-only gateway. The test buys tickets through the API and obtains its outbox events from actual accepted validations.
- **Command** `py -3 tests/integration/tvl10_validation_occupancy.py --measure-load` from the detached integration worktree.
- **Result (2026-11-28)** `TVL-10 PASS`. All eight services became healthy. The first ticket was exhausted in the My Tickets API and occupancy rose from zero to one. Same-key replay, duplicate-use rejection and republishing preserved the count of one. A second eligible ticket was accepted on the full trip while RabbitMQ was stopped and its event remained in the outbox. After recovery, occupancy reached two exactly once, the trip remained full and the dead-letter queue was empty. Compose removed the test containers, network and volumes.
- **Load sample** The integrated stack accepted 40 requests submitted with up to 12 concurrent workers in 0.285 s (140.40 validations/s) and eventually counted all 40. The rate measures HTTP acceptance on this local run. Occupancy convergence was checked after the timed interval. The result exceeds the repository's approximate 20/s target in this sample. Sustained deployment throughput was outside the measurement.

```text
PASS: simulator accepted the ticket, My Tickets shows it exhausted, occupancy 0 -> 1.
PASS: RabbitMQ delivered a second publication of the same event without double-counting.
PASS: full trip accepted a second ticket, RabbitMQ recovered, occupancy 1 -> 2 exactly once.
LOAD: 40 accepted requests in 0.285 s (140.40 validations/s); local sample, repository target about 20/s.
TVL-10 PASS
```

#### Reproduce the Compose run

The merged PR #13 supplies the Core endpoint, the outbox publisher and the occupancy consumer. From the updated feature checkout, run this command with Docker Desktop open.

```powershell
py -3 tests/integration/tvl10_validation_occupancy.py --measure-load
```

The runner uses a fresh Compose project and removes its test containers and volumes on exit. Omit `--measure-load` to run the functional scenarios alone. The result above remains evidence for the original checkpoint tested with the integration patch.

### TASK-TVL-11 — Regressions and PR checks

| Check | Command and scope | Observed result |
|---|---|---|
| Ticketing static analysis | `mvn -B pmd:check` from `DEV/services/ticketing`; `mvn -f DEV/services/ticketing/pom.xml -B checkstyle:check` from the root | **Pass (2026-11-28, 16:42 and 16:46 UTC).** PMD 7.17.0 passed after replacing the checked `ResultSet.next()` ternary with an explicit conditional in `ValidationEventOutbox`. Checkstyle reported zero violations. Both commands returned `BUILD SUCCESS`. |
| Ticketing full suite | `mvn -B verify` from `DEV/services/ticketing` with Docker running | **Pass (2026-11-28, 16:41 UTC).** 201 tests, zero failures, errors or skips. `BUILD SUCCESS` (1 min 28 s). Flyway applied migrations V1–V5 on disposable PostgreSQL databases. |
| Core full suite on the integration baseline | `mvn -f DEV/services/core/pom.xml -B verify` from the detached integration worktree | **Pending.** The Compose pass exercises the real occurrence and occupancy APIs. |
| Validator CLI | `python3 -m unittest discover -s DEV/tools/validator-simulator -v` | **Pass.** Six tests in 3.286 s in the workspace. Prior Windows run also passed. |
| Frontend lint | `npm run lint -- --max-warnings=0` from `DEV/frontend` | **Pass.** Exit 0. |
| Frontend unit suite | `npm run test:unit -- --coverage` from `DEV/frontend` | **Pass.** 54 tests in 11 files. |
| Frontend production build | `npm run build` from `DEV/frontend` | **Pass.** TypeScript and Vite completed. |
| Feature PR CI and dev deployment | Inspect the Actions results and actual job statuses for the proposed head. The existing pipeline uses component path filters. | **Pending.** No run for the proposed head was available to verify. The local TVL-10 run is separate evidence. |

The local Ticketing results were obtained at checkpoint `05ef8f5` with the PMD correction in the working tree, before the final evidence commit. The TVL-10 Compose result predates that correction and is recorded against its own integration baseline.

The workspace frontend run used Node 24.22.3 and dependencies from a local checkout with a byte-identical lockfile. Vitest emitted React Router migration warnings. The PL7 record links the existing CI definitions in [ci.yml](../../../../.github/workflows/ci.yml) and [cd-dev.yml](../../../../.github/workflows/cd-dev.yml). Record the exact commit, passing or skipped jobs and run URL when a real check is available.

### Validity follow-up — RV-02/RV-03 (TASK-TVL-05/09/11)

The earlier results above are historical baseline evidence. The subsequent increment proposes a 365-day fixed maximum validity from issuance for journey tickets without stored expiry and 30-day fixed monthly validity from first acceptance. My Tickets now projects the effective deadline and state without changing stored rows. Existing daily activation, stored deadlines and terminal states are preserved. No Core, outbox, event or migration changes are included. The team still needs to confirm the durations and read-time state choice.

| Scope | Test identifier | Observed result |
|---|---|---|
| RF-026 / REQ-TVL-05 | `TicketValidationRulesTest.apply_JourneyWithoutStoredExpiry_RejectsAtIssuanceDeadline`, `apply_UnactivatedMonthlyPass_ActivatesFor30DaysAndPreservesWindow`, `apply_UnknownPass_StillRequiresConfiguredValidityPolicy` | **Pass.** All 15 cases in `TicketValidationRulesTest` passed, including the listed boundary, window and unknown-policy checks. |
| REQ-TVL-02/03/05/08 | `TicketValidationAcceptanceTest.validate_ElapsedJourneyWithoutStoredExpiry_RejectsWithoutHistoryOrEvent`, `validate_MonthlyPass_ActivatesAndStagesOneEvent` | **Pass.** All 15 cases in `TicketValidationAcceptanceTest` passed, including the listed rejection, balance, outbox, acceptance and replay checks. |
| RF-024/025/026 | `PassengerTicketsIntegrationTest.elapsedJourneyWithoutStoredExpiry_ProjectsExpiryWithoutChangingDatabase`, `elapsedStoredWindow_ProjectsExpiryButPreservesTerminalStates`, `previouslyValidatedTicket_ReturnsPersistedStateAndActualValidity` | **Pass.** All 19 cases in `PassengerTicketsIntegrationTest` passed after correcting the exhausted-ticket fixture to use a positive catalogue journey limit and zero remaining journeys. |
| Ticket Purchase browser regression | `DEV/frontend/e2e/ticket-purchase.spec.ts` | Pending execution. A journey ticket now displays a deadline; unactivated passes still show no expiry. |

- **Commands** From the repository root with Docker Desktop running: `mvn -f DEV/services/ticketing/pom.xml -B verify` and `mvn -f DEV/services/ticketing/pom.xml -B checkstyle:check pmd:check`. Rebuild the local stack and rerun the existing Ticket Purchase Playwright suite with `npm run test:e2e -- e2e/ticket-purchase.spec.ts` from `DEV/frontend`. Inspect the updated PR checks. Do not treat the earlier 201-test result as a result of this increment.
- **Observed results (2026-11-28)** The initial Maven run executed 211 tests with zero assertion failures and one fixture error (`ck_ticket_types_journey_limit_positive`). After correcting the fixture, Maven `verify` reported 211 tests, zero failures, errors or skips and `BUILD SUCCESS` at 17:29:59 UTC. Flyway V1–V5 applied successfully. The separate Checkstyle and PMD 7.17.0 command reported zero Checkstyle violations and `BUILD SUCCESS` at 17:30:23 UTC. `git diff --check` reported only LF/CRLF conversion warnings. The browser regression and checks of the updated PR head remain pending.

### PR #15 update against main (2026-12-05)

- **Baseline** `main` at `4532011` and the existing PR head `ede9c2b`. The Core endpoint, staff authorization and occupancy publisher and consumer are present in `main`. The V4 migration and outbox writer matched both branches byte for byte.
- **Conflict resolution** The catalogue migration tests now assert the seeded and preserved data after the complete Flyway run, removing the fixed total that differed between V4 and V5. The V3-to-latest case checks that both the outbox and validation history tables are present and initially empty while the issued data is preserved.
- **Verification** Frontend lint and build passed, along with 92 Vitest tests and all six validator CLI tests. Playwright discovered the five ticket-purchase cases. The updated branch passed Maven and the live Compose scenarios on Windows Docker Desktop.

- **Static analysis after fast-forward** Checkstyle reported zero violations at `649e7b5`. PMD 7.17.0 reported one violation and stopped the run before `verify`. The new `ValidationOutboxPublisher` contained the same ternary over `ResultSet.next()` previously associated with PMD issue #7063. The condition now uses an explicit branch. A Java 21 check with a test double verified the row mapping for an empty result, a pending row and a null correlation ID. The reported rerun completed with `BUILD SUCCESS` at 16:40:18 UTC. Maven ran 215 tests with zero failures, errors or skips, including four catalogue migration tests and four outbox integration tests.

- **Live Compose rerun (2026-12-05)** `py -3 tests/integration/tvl10_validation_occupancy.py` returned `TVL-10 PASS` on the merged Core and Ticketing baseline with the publisher correction applied. Eight services became healthy. An accepted ticket was exhausted and raised occupancy from zero to one. Same-key replay, duplicate use and republishing preserved that count. A second ticket was accepted on a full trip during the broker outage and raised occupancy from one to two exactly once after recovery. Compose removed the temporary stack. This was the functional run. The November load sample remains recorded above.

### PR #15 calendar follow-up — TVL-12 (2026-12-06)

- **Scope** The Core endpoint invoked by Ticketing checks the weekday and active schedule and line. Ticketing reports `TRIP_NOT_SCHEDULED` before any writes. The RF-037 dated occupancy display finding is recorded in the review for its owning feature.
- **Regression coverage** `TripOccurrenceControllerTest` covers the weekday and inactive schedule or line. `CoreTripOccurrenceClientHttpTest` covers the 404 mapping. The existing Compose test exercises the refusal through the simulator, verifies that the request creates no occurrence, validation record or outbox row, then validates the same ticket on its scheduled day.
- **Observed results** A live run with both Java services and PostgreSQL 16.16 rejected a wrong weekday, an inactive schedule and an inactive line. The ticket balance, validation history and outbox were unchanged after the rejected requests and Core had created no occurrence. The scheduled attempt returned HTTP 201 and a replay returned HTTP 200 with the same validation ID and one outbox row. Core compiled and passed Checkstyle. Ticketing passed Checkstyle, PMD 7.17.0 and all 25 targeted tests.
- **Windows verification (2026-12-06)** `mvn -f DEV/services/core/pom.xml -B verify` passed 206 tests at 15:55:53 UTC. `mvn -f DEV/services/ticketing/pom.xml -B verify` passed 216 tests at 15:57:53 UTC. Both builds reported zero failures, errors or skips.
- **Compose verification (2026-12-06)** `py -3 tests/integration/tvl10_validation_occupancy.py` returned `TVL-10 PASS`. The simulator rejected the off-schedule request before the occurrence or event was created. Acceptance on the scheduled date, request replay and duplicate delivery preserved the expected occupancy. The full-trip broker recovery case reached occupancy two exactly once. Compose cleaned up its test resources.
- **Pending** Review and CI on the PR head after publication. Date-specific calendars and cancellation scope remain business decisions.

### PR #15 scheduled validation window — TVL-13 (2026-12-06)

- **Boundaries** New attempts use the inclusive window from 15 minutes before scheduled departure to 30 minutes after scheduled arrival. The Core resolves scheduled instants from stop sequence in Lisbon time. Ticketing enforces the window before editing the ticket or persisting acceptance. A retry of an accepted request returns the original acceptance even after the window closes.
- **Targeted verification** Java 21 and PostgreSQL 16.16. Maven passed all 9 Core controller tests and all 57 selected Ticketing tests, with zero failures, errors or skips. The PostgreSQL-backed tests used a local PostgreSQL instance in a temporary test copy because Docker was unavailable. Checkstyle reported zero violations for both modules and Ticketing passed PMD 7.17.0. All six simulator unit tests passed and the updated Compose runner passed Python syntax validation.
- **Live HTTP verification** Real Core and Ticketing processes with PostgreSQL rejected an unscheduled weekday (404) and the same weekday one week ahead or behind (422). After the three refusals, one journey remained and history and outbox were empty. A qualifying request returned 201, a same-key replay returned 200 with the same validation ID, and the database contained one accepted validation and one staged event.
- **15-minute opening** Reran all 57 targeted Ticketing tests against the revised rule with PostgreSQL 16.16. All passed, including acceptance at exactly 15 minutes before departure and rejection one microsecond before that limit. Checkstyle and PMD 7.17.0 passed.
- **Pending** Rerun full Maven suites and the updated TVL-10 Compose scenario, including RabbitMQ delivery, before recording full-stack evidence for this increment. Obtain team confirmation of the proposed margins at PR review.

## AI assistance and human decisions

- **Tool and representative instruction** GPT-6 / Codex derived the TVL-01 integration test from the PL6 scenario. The test uses real Ticketing HTTP handling and PostgreSQL. A local HTTP fixture provides Core identity and occurrence responses.
- **Human decisions** The user supplied the local Maven result for TASK-TVL-02. The test provisionally follows the staff JWT, service date, create response and URI shape proposed in `design.md`. Team approval of those choices is pending. The fixture starts from an issued and eligible ticket, without encoding a numeric journey validity period.
- **Artifact refinements** Linked the acceptance test identifier to the scenario and task, and recorded the local RED result. The history assertion targets the proposed `ticket_validations` schema after the API response has been checked. TASK-TVL-03 introduces that schema through Flyway V5.

## Limitations and reflection

- **Remaining work** Rerun the full Maven suites and TVL-10 Compose for TVL-13 and record the actual PR checks. The full post-midnight repeat scenario, the missing outline assertions and outbox absence under Core failure remain pending, as does the live Core outage check. The validity defaults and the scheduled validation margins still need team confirmation. Date-specific holiday/special calendars and cancellation scope remain open. Confirm CI and the shared deployment after publishing the integrated branch.
- **Reflection** The controlled Core fixture made the HTTP acceptance and PostgreSQL transition easy to diagnose. The isolated stack added evidence that an event staged by a real validation reached the occupancy consumer, survived a broker outage and was counted once after republication. The user ran the trial on Docker Desktop and supplied the console output. The isolated project made deliberate broker downtime and volume cleanup repeatable.
