# Implementation & Validation Tasks: Ticket Validation

**Branch** `14-feat-ticket-validation`  
**Issue** #14  
**SDLC phase** PL6 — Part 4: Task decomposition  
**Status** PL7 baseline verification recorded. The TVL-10 integration run passed; the subsequent validity follow-up passed backend regression and static analysis, with browser regression and updated PR checks pending.\
**Baseline** [Requirements](requirements.md) and [technical design](design.md)

## 1. Task dependencies

```mermaid
flowchart TD
    T01["01 Review decisions"]
    T02["02 Prepare failing test"]
    T03["03 Add validation history"]
    T04["04 Resolve Core occurrence"]
    T05["05 Implement ticket rules"]
    T06["06 Implement acceptance transaction"]
    T07["07 Expose validation API"]
    T08["08 Add validator simulator"]
    T09["09 Test failures and concurrency"]
    T10["10 Verify full Compose flow"]
    T11["11 Record evidence and CI"]

    T01 --> T02
    T01 --> T04 & T05 & T08
    T02 --> T03 & T05
    T03 & T05 --> T06
    T04 & T06 --> T07
    T07 --> T08 & T09
    T08 & T09 --> T10
    T10 --> T11
```

The initial PL7 slice is **TVL-01**. A validator submits an eligible single-journey ticket and receives an acceptance. PostgreSQL holds one validation and the ticket is exhausted. Once the outbox is wired in, the same case checks that the transaction stages one event. Capture the first executable test run before implementing validation behaviour. A compile or environment failure is evidence of a setup problem. If the test already passes, investigate its coverage and record what was observed.

The scope comes from the official assignment, the team requirements and the repository steering. Draft PR #13 provides the Core occurrence model and accepted-validation outbox. Verify the integration baseline before running the full stack and preserve the draft's migration numbering. The independent Ticketing tests can use a test double at the Core HTTP boundary. Results from those tests cover Ticketing behaviour. The real Core and RabbitMQ path is verified in TASK-TVL-10.

## 2. Detailed tasks

### TASK-TVL-01 — Review the implementation decisions

- **Type** Specification review
- **Repository area** `.ai/sdd/specs/ticket-validation/`
- **Traceability** `REQ-TVL-02`, `REQ-TVL-04`–`REQ-TVL-08` and `TVL-03`–`TVL-10`
- **Dependencies** Reviewed PL6 requirements and design drafts, plus the contract from draft PR #13.
- **Action** Confirm the access model, key replay semantics, maximum journey-ticket validity, monthly calculation, service date handling and ownership of the Core endpoint. Record decisions in the spec as they are agreed. Start the initial slice using agreed rules and keep unresolved decisions attached to the tasks they affect.
- **Completion condition** Each decision has a documented outcome or an explicit open question and affected task. The expected outcome for TVL-01 is testable.

### TASK-TVL-02 — Establish the PL7 test-first baseline

- **Type** Test-first API and persistence
- **Repository area** `DEV/services/ticketing/src/test/` and `.ai/sdd/specs/ticket-validation/validation.md`
- **Traceability** `REQ-TVL-01`, `REQ-TVL-03`, `REQ-TVL-05` and `TVL-01`
- **Dependencies** TASK-TVL-01 for the first-slice contract.
- **Action** Reuse Ticketing's JUnit 5, Spring Boot and PostgreSQL Testcontainers setup. Create an eligible issued ticket and a controlled dated occurrence response. Assert the API verdict, one accepted history row and exhaustion after use, as the implementation becomes available. Run an executable acceptance test against the existing baseline first and record its command and result.
- **Completion condition** `validation.md` contains the first run and its actual output. Any missing behaviour is distinguishable from an environment failure. Actual implemented test identifiers follow `Method_Scenario_ExpectedResult` and are synchronised across the test source, this file and `validation.md` during PL7.
- **Prepared test** `TicketValidationAcceptanceTest.validate_EligibleSingleJourney_RecordsAcceptanceAndExhaustsTicket`. Local RED recorded on 2026-11-28. Expected `201`, received `403`. Maven reported one assertion failure and zero errors. See `validation.md` for the command and evidence. The post-implementation run passed in TASK-TVL-07 (RED to GREEN).

### TASK-TVL-03 — Persist accepted validation history

- **Type** Backend database and persistence
- **Repository area** `DEV/services/ticketing/src/main/resources/db/migration/` and the Ticketing validation package
- **Traceability** `REQ-TVL-03`, `REQ-TVL-04`, `REQ-TVL-08` and `TVL-01`, `TVL-05`, `TVL-06`
- **Dependencies** TASK-TVL-02. Reserve V4 for the outbox from draft PR #13 and confirm the next available version against the integration baseline.
- **Action** Add the migration and persistence mapping for accepted validation IDs, ticket IDs, external occurrence UUIDs, instants, outcomes and the data used for idempotency. Apply unique constraints for ticket plus occurrence and operator plus key. Preserve the existing purchase and catalogue data.
- **Completion condition** PostgreSQL migrates both a clean database and a previously migrated Ticket Purchase database. Persistence tests demonstrate that duplicate combinations are rejected and the existing catalogue and issued tickets remain usable.
- **Implemented** `V5__create_ticket_validations.sql`, `TicketValidation` and `TicketValidationRepository`. V4 remains assigned to the outbox in draft PR #13. The targeted tests use disposable PostgreSQL instances. Shared or persistent deployment must apply V4 before V5.
- **Prepared tests** `TicketCatalogueSeedMigrationTest.migration_ExistingV3Database_AddsValidationHistoryWithoutChangingIssuedTickets`, `TicketingRepositoryIntegrationTest.validation_AcceptedHistory_RetainsIdentityAndReplayFields`, `TicketingRepositoryIntegrationTest.validation_SameTicketAndOccurrence_RejectsSecondHistoryEntry`, and `TicketingRepositoryIntegrationTest.validation_SameOperatorAndKey_RejectsHistoryForDifferentOccurrence`. The local targeted run passed all 15 tests. See `validation.md` for the migration and PostgreSQL constraint evidence.

### TASK-TVL-04 — Resolve a dated occurrence through Core

- **Type** Backend service integration
- **Repository area** `DEV/services/core/` and the Ticketing Core HTTP client
- **Traceability** `REQ-TVL-01`, `REQ-TVL-07`, `REQ-TVL-08` and `TVL-07`, `TVL-09`, `TVL-10`
- **Dependencies** TASK-TVL-01 for the endpoint and access contract. The Core implementation uses the occurrence resolver and migration in draft PR #13.
- **Action** Expose the agreed internal Core operation over the existing service network and delegate to the existing resolver. On the Ticketing side, call it using the planned-trip UUID and explicit departure service date. Propagate correlation IDs and map an unknown trip and Core unavailability to the documented API outcomes.
- **Completion condition** Given the same trip and service date, repeated calls return the same occurrence UUID. A trip across midnight keeps its departure date. The tests cover an unknown trip, denied access and an unavailable Core.
- **Implemented against the proposed contract** Ticketing now has a Core occurrence HTTP client. The Core controller, staff matcher and controller test are prepared as a patch based on the supplied PR #13 draft. Apply that patch only to an integration base containing the draft resolver. The validation API calls the client from TASK-TVL-07 onwards.
- **Prepared tests** `CoreTripOccurrenceClientHttpTest` and `TripOccurrenceControllerTest`. The first exercises the exact HTTP contract, departure date, JWT and correlation headers, and upstream error mapping. The second verifies delegation and role-based access. The local Ticketing run passed all 12 tests. The real service-to-service flow passed on the integration baseline in TASK-TVL-10. The separate Core Maven tests and full post-midnight scenario remain pending.

- **Test identifiers** `CoreTripOccurrenceClientHttpTest` (`resolve_KnownTripAndDepartureDate_ForwardsStaffTokenAndCorrelationId`, `resolve_KnownCoreNotFoundReason_PreservesRejection`, `resolve_CoreHttpError_MapsExpectedStatusAndCode`, `resolve_MismatchedServiceDate_RejectsCoreResponse`, `resolve_CoreTimeout_FailsWithServiceUnavailable`) and `TripOccurrenceControllerTest` (`resolve_RepeatedStaffRequest_ReturnsResolverUuidAndDepartureDate`, `resolve_AnonymousRequest_RejectsBeforeCallingResolver`, `resolve_PassengerRequest_RejectsBeforeCallingResolver`, `resolve_InvalidServiceDate_ReturnsBadRequest`, `resolve_UnknownTrip_ReturnsResolverError`).

- **PR #15 follow-up (TVL-12)** Core checks the weekly timetable and active line and schedule before resolving a dated occurrence. Ticketing preserves the rejection code. The regression checks are `TripOccurrenceControllerTest.resolve_wrongDepartureWeekday_returnsNotScheduledWithoutCreatingOccurrence`, `resolve_inactiveScheduleOrLine_returnsNotScheduledWithoutCreatingOccurrence`, `CoreTripOccurrenceClientHttpTest.resolve_KnownCoreNotFoundReason_PreservesRejection` and the off-schedule scenario in `tvl10_validation_occupancy.py`.
- **Trip window (TVL-13)** Core returns departure and arrival instants from the dated stop timetable. `TripOccurrenceControllerTest.resolve_summerTripAcrossMidnight_returnsTimetableInstantsAndKeepsDepartureDate` covers the overnight date and Lisbon offset. `TripOccurrenceControllerTest.resolve_tripWithoutStopTimes_rejectsWithoutCreatingOccurrence` and `CoreTripOccurrenceClientHttpTest.resolve_MissingOrReversedTimetable_RejectsCoreResponse` cover failures in the timetable contract.

### TASK-TVL-05 — Implement the ticket validation rules

- **Type** Backend domain and unit tests
- **Repository area** Ticketing ticket and validation packages and their tests
- **Traceability** `REQ-TVL-02`, `REQ-TVL-05` and `TVL-01`–`TVL-04`
- **Dependencies** TASK-TVL-02 for the first executable baseline. The monthly and maximum validity cases require the relevant TASK-TVL-01 decisions.
- **Action** Use the existing ticket state and balance fields. Implement journey consumption, daily-pass activation and rejection of ineligible tickets. Add the reviewed validity rules using a clock that can be fixed in tests. Preserve the original activation and expiry on later accepted uses.
- **Completion condition** Tests demonstrate the correct remaining count and state, daily-pass expiry 24 hours after first acceptance, retention of the original pass window, and explicit reasons for expired, cancelled and exhausted tickets. Once the open validity policies are agreed, add their boundary cases.

- **Implemented for the initial slice** The domain logic consumes the issued balance, activates the 24-hour pass, preserves an existing validity window and rejects terminal states and elapsed expiry dates. It uses the instant supplied by the caller. TASK-TVL-06 reads that instant once from its clock and reuses it for history. The maximum journey validity and first activation of monthly passes were open at that checkpoint.
- **Verification** The targeted local Maven run passed all 12 unit cases. The later validity follow-up remains outside this result. See `validation.md`.
- **Test identifiers** `TicketValidationRulesTest` (`apply_SingleJourney_ConsumesJourneyAndExhaustsTicket`, `apply_TenJourneyTicket_ConsumesOnePerUseAndKeepsFirstUse`, `apply_LegacyJourneyTicket_UsesItsIssuedJourneyBalance`, `apply_DailyPass_ActivatesFor24HoursAndKeepsOriginalWindow`, `apply_DailyPassAtExpiry_RejectsWithoutChangingWindow`, `apply_JourneyTicketWithStoredExpiry_RejectsAtDeadlineWithoutConsumption`, `apply_TerminalState_RejectsWithReasonAndPreservesTicket`, `apply_ZeroBalance_RejectsWithoutConsumingAnotherJourney`, `apply_MonthlyPassWithWindow_UsesStoredDates`, `apply_UnactivatedMonthlyPass_RequiresAgreedValidityPolicy`).

- **Validity follow-up (RV-02/RV-03)** Implemented provisional 365-day journey validity from issuance (including existing tickets with null expiry), 30-day monthly activation, and read-time effective expiry/state. Preserved the daily rule, stored deadlines and terminal states. Extended `TicketValidationRulesTest`, `TicketValidationAcceptanceTest`, `PassengerTicketsIntegrationTest` and the existing Ticket Purchase browser test. Backend verification passed; browser regression and team approval remain pending. See the follow-up in `validation.md`.

### TASK-TVL-06 — Implement atomic acceptance and idempotency

- **Type** Backend transaction and messaging integration
- **Repository area** Ticketing validation service, persistence and validation outbox packages
- **Traceability** `REQ-TVL-02`–`REQ-TVL-05`, `REQ-TVL-08` and `TVL-01`, `TVL-05`, `TVL-06`
- **Dependencies** TASK-TVL-03 and TASK-TVL-05. Real event staging uses the outbox supplied by draft PR #13.
- **Action** Process a resolved occurrence under a database transaction that serialises mutations on the same ticket. Recheck the idempotency key and prior use before accepting. Persist the accepted validation, update the ticket and stage the existing outbox event in the transaction. Handle a winning concurrent request by reading its committed result after ending the losing transaction.
- **Completion condition** A successful attempt produces one history row, one ticket update and one staged event with matching identifiers. Replaying an accepted request produces no further writes. A distinct attempt on the same ticket and occurrence is rejected. A staging failure rolls back the accepted write and ticket update.

- **Implemented** `TicketValidationService` locks the ticket, checks replay and duplicate use, and writes history, ticket updates and the event in one transaction. V4 and the outbox writer were initially included unchanged from draft PR #13. TASK-TVL-11 made a behaviour-preserving PMD correction to the writer; V4 is unchanged. The publisher remains part of the PR #13 integration.
- **Verification** The local Maven run passed all six PostgreSQL transaction cases and twelve rule cases, including rollback and concurrent requests. See `validation.md` for the evidence.
- **Test identifiers** `TicketValidationTransactionIntegrationTest` (`validate_AcceptedRequest_PersistsOneHistoryAndOutboxEntryAcrossReplay`, `validate_SameOccurrenceWithNewKey_RejectsWithoutAnotherJourney`, `validate_SameOperatorKeyWithChangedRequest_RejectsBeforeCallingCoreAgain`, `validate_OutboxInsertFails_RollsBackTicketAndHistory`, `validate_ConcurrentAttemptsForLastJourney_AcceptsOnlyOneOccurrence`, `validate_ConcurrentSameKeyAcrossTickets_RollsBackLosingAttempt`).
- **Trip window (TVL-13)** Ticketing evaluates the proposed margins at the acceptance transaction's clock instant. `TicketValidationTransactionIntegrationTest.validate_InsideInclusiveTripWindow_Accepts` and `validate_OutsideTripWindow_RejectsWithoutWrites` cover both limits and rejection without ticket, history or outbox writes. `validate_AcceptedRequest_PersistsOneHistoryAndOutboxEntryAcrossReplay` covers replay after closure.

### TASK-TVL-07 — Expose the validation API

- **Type** Backend API and security
- **Repository area** Ticketing validation API and security configuration
- **Traceability** `REQ-TVL-01`–`REQ-TVL-05`, `REQ-TVL-07`, `REQ-TVL-08` and `TVL-01`, `TVL-04`–`TVL-07`, `TVL-09`
- **Dependencies** TASK-TVL-04 and TASK-TVL-06.
- **Action** Add validated DTOs and wire the endpoint into the existing authentication and error handling. Use the reviewed authorisation and idempotency contracts. Return the stored result for an accepted replay and a project-format error for rejected requests. Keep the validator's role and rejection reason consistent with both the Core response and the simulator.
- **Completion condition** Authenticated API calls cover acceptance, replay, an unknown ticket, invalid requests, business rejections, conflicting keys and unavailable Core. Missing authentication and unauthorised roles receive the corresponding API errors. TVL-01 passes against real PostgreSQL.

- **Implemented** The new POST route requires a verified staff principal. It validates the request and idempotency key, forwards the verified bearer token for Core resolution, and maps a fresh acceptance to 201 or an accepted replay to 200. API responses use the existing error envelope.
- **Verification** The existing TVL-01 test retains its original acceptance assertions and now also checks the staged outbox row. The local Maven run passed all 40 selected tests, including 12 API acceptance cases. TVL-01 now returns 201 and verifies history, ticket exhaustion and the staged outbox entry. The Core fixture controls the HTTP boundary. See `validation.md` for the test command and results.
- **Test identifiers** `TicketValidationAcceptanceTest` (`validate_EligibleSingleJourney_RecordsAcceptanceAndExhaustsTicket`, `validate_SameKeyAndPayload_ReturnsOriginalAcceptance`, `validate_SameKeyAndChangedPayload_ReturnsConflict`, `validate_SameOccurrenceWithNewKey_ReturnsConflict`, `validate_UnknownTicket_ReturnsNotFound`, `validate_InvalidServiceDate_ReturnsBadRequest`, `validate_MissingIdempotencyKey_ReturnsBadRequest`, `validate_AnonymousRequest_ReturnsUnauthorized`, `validate_PassengerRequest_ReturnsForbidden`, `validate_ExpiredTicket_ReturnsReasonAndPreservesJourney`, `validate_CoreOccurrenceUnavailable_ReturnsServiceUnavailableAndPreservesJourney`).

### TASK-TVL-08 — Add the validator simulator

- **Type** Simulator client
- **Repository area** `DEV/tools/validator-simulator/`
- **Traceability** `REQ-TVL-01`, `REQ-TVL-03`, `REQ-TVL-04`, `REQ-TVL-06` and `TVL-08`
- **Dependencies** TASK-TVL-07 and the simulator access decision in TASK-TVL-01.
- **Action** Provide the proposed CLI client. Take the ticket and planned-trip identifiers and service date, use the configured endpoint and authorised session, and present the returned verdict. Preserve the key for retries of the same attempt. Document one success and one refusal.
- **Completion condition** The simulator calls the actual HTTP API and shows a readable result in both cases. An interrupted request can be retried with the same key.

- **Implemented** `validate_ticket.py` submits the staff-authenticated request and reports the API verdict. The CLI prints the key before sending so the operator can reuse it after a transport error. The [usage guide](../../../../DEV/tools/validator-simulator/README.md) covers acceptance, an accepted replay and a rejection.
- **Verification** Six CLI tests passed against an HTTP fixture in both the workspace and the Windows local run. Acceptance and rejection against the actual application also passed in TASK-TVL-10.
- **Test identifiers** `ValidatorSimulatorTest` (`test_cli_acceptedTicket_sendsContractAndDisplaysVerdict`, `test_cli_rejectedTicket_displaysApiReason`, `test_cli_lostResponse_reusesOriginalKeyWhenRetried`, `test_cli_coreUnavailable_preservesKeyForRetry`, `test_cli_redirect_doesNotFollowWithBearerToken`, `test_cli_invalidServiceDate_doesNotSendRequest`).

### TASK-TVL-09 — Verify failure handling and concurrent requests

- **Type** Backend integration and regression tests
- **Repository area** `DEV/services/ticketing/src/test/`, `DEV/services/core/src/test/` and `.ai/sdd/specs/ticket-validation/validation.md`
- **Traceability** `REQ-TVL-02`–`REQ-TVL-05`, `REQ-TVL-07`, `REQ-TVL-08` and `TVL-02`–`TVL-07`, `TVL-09`
- **Dependencies** TASK-TVL-07.
- **Action** Use the existing PostgreSQL test harness for the last journey, concurrent use across occurrences, duplicate requests and outbox rollback. Cover expiry boundaries with a fixed clock and exercise the Core-unavailable path. Include a regression assertion that an accepted validation is reflected in the existing My Tickets read response.
- **Completion condition** Concurrent requests on the last journey cannot consume it twice. Rejections and transaction failures leave no accepted validation or outbox row. Test logs identify the scenarios and observed results.

- **Implemented** The existing tests cover expiry, last-journey contention, duplicate and changed-payload requests and an unavailable Core. Added concurrent identical requests and a regression through My Tickets after staff validation. The rollback test now retries with the original key once the staging failure is removed.
- **Verification** The targeted local Maven suite passed all 46 tests, including the new concurrent replay and My Tickets cases. See `validation.md`. The real-stack validation is recorded in TASK-TVL-10.
- **Tests added or extended** `TicketValidationAcceptanceTest.validate_PassengerReadsTicketAfterAcceptance_SeesUpdatedBalanceAndState`, `TicketValidationTransactionIntegrationTest.validate_ConcurrentIdenticalRequests_ReturnsSameAcceptanceAndStagesOneEvent` and `TicketValidationTransactionIntegrationTest.validate_OutboxInsertFails_RollsBackTicketAndHistory` (now also checks retry after recovery).

- **Validity follow-up** Added boundary, rejection without history/outbox, monthly acceptance and replay, and read-only My Tickets coverage. The existing browser regression now distinguishes journey deadlines from unactivated passes. Backend cases passed; browser execution remains pending.

### TASK-TVL-10 — Verify the full validation and occupancy flow

- **Type** End-to-end and system validation
- **Repository area** Existing end-to-end suites, Docker Compose and `.ai/sdd/specs/ticket-validation/validation.md`
- **Traceability** `REQ-TVL-01`, `REQ-TVL-03`–`REQ-TVL-06`, `REQ-TVL-08` and `TVL-01`, `TVL-08`, `TVL-10`, `TVL-11`
- **Dependencies** TASK-TVL-08, TASK-TVL-09 and the real PR #13 publisher and consumer on the integration baseline.
- **Action** Start the stack with existing Compose conventions, make a real validation request and observe the ticket in My Tickets and occupancy through the Core API. Retry the request and exercise event redelivery. Validate a different eligible ticket when the trip is full. Capture the relevant local throughput evidence against the repository target of about 20 validations per second.
- **Completion condition** Occupancy rises by exactly one for an accepted validation despite retry and redelivery. A valid ticket is accepted on a full trip and occupancy increases again. Record the exact commands, observed results and any scenario still pending. The occupancy evidence starts at the validation API.
- **Implementation** `tests/integration/tvl10_validation_occupancy.py` uses an isolated Compose project to verify real acceptance, My Tickets, replay, duplicate event delivery, and RabbitMQ recovery while the trip is full. The optional load sample measures 40 validations. The instructions in [validation.md](validation.md#task-tvl-10--end-to-end-validation-and-occupancy) use a detached worktree for the draft #13 integration code.
- **Verification** `TVL-10 PASS` on Windows Docker Desktop at feature commit `05ef8f5` with the PR #13 integration patch. Accepted validation, replay and redelivery all left exactly one occupancy increment. After a RabbitMQ outage, accepting a second ticket on the full trip advanced occupancy from one to two. The 40-request local sample measured 140.40 validations/s. See [validation.md](validation.md#task-tvl-10--end-to-end-validation-and-occupancy).

### TASK-TVL-11 — Record PL7 evidence and verify PR checks

- **Type** CI and delivery evidence
- **Repository area** Existing CI checks and `.ai/sdd/specs/ticket-validation/`
- **Traceability** `REQ-TVL-01`–`REQ-TVL-08` and `TVL-01`–`TVL-11`
- **Dependencies** TASK-TVL-10.
- **Action** Reconcile test names and evidence with the scenario matrix. Run the relevant backend and existing frontend regression checks using the repository's commands. Record the PR checks and any missing integration evidence. Update the spec when implementation decisions change and use the repository's branch-tagged commit format.
- **Completion condition** Every scenario maps to a test and an observed result or an explicit pending entry. Relevant PR checks and any limitations are documented for review.

- **Evidence** The scenario matrix identifies the verified layers and pending cases. Full Ticketing Maven verification passed all 201 tests with zero failures, errors or skips. Checkstyle and PMD passed after the behaviour-preserving `CheckResultSet` correction to the outbox writer. Frontend lint, all 54 Vitest tests, the production build and all six CLI fixture tests passed. Core Maven verification and actual branch PR checks remain pending; the full post-midnight scenario and remaining outline assertions are documented as partial. See [validation.md](validation.md#task-tvl-11--regressions-and-pr-checks).

- **Follow-up verification** The earlier branch checks were reported green by the user. After the validity increment and fixture correction, Ticketing Maven verify passed all 211 tests with zero failures, errors or skips. Checkstyle and PMD passed. The existing Ticket Purchase browser regression and updated PR checks remain pending. The TVL-10 result remains evidence of its original integration baseline.

## 3. Deferred or out of scope

- Payments, purchase recovery, catalogue administration, refunds and ticket transfers.
- Occupancy calculations, public occupancy screens and capacity management, which belong to the separate PR #13 scope. This feature supplies the accepted validation event and verifies the integrated flow.
- A production hardware validator and a new passenger UI. The simulator uses the API and the existing My Tickets view reflects the result.
- Archiving refused attempts under the initial design. The validator receives the reason for each refusal.
