# Implementation & Validation Tasks: Ticket Validation (RF-027 to RF-032)

## 1. Scheduled Occurrences & Access (RF-027, RF-028)

- [x] 1.1 Resolve an occurrence from the active timetable and departure service date
  - **Type:** Backend | **Repository:** `DEV/services/core` | **Area:** Internal occurrence resolver | **Traceability:** RF-005, RF-027, RF-028 | **Dependencies:** Existing Core timetable and staff access
  - **Completion:** `TripOccurrenceControllerTest` verifies repeat resolution, mixed local dates across midnight, wrong weekday, inactive schedule or line, and missing timetable.

- [x] 1.2 Enforce staff access and map the occurrence API response
  - **Type:** Backend | **Repository:** `DEV/services/ticketing` | **Area:** Validation API and Core client | **Traceability:** RF-027, RF-029, RNF-005, RNF-006, RNF-009 | **Dependencies:** 1.1
  - **Completion:** `TicketValidationAcceptanceTest` covers anonymous and passenger requests, missing keys, unknown tickets and Core unavailability. `CoreTripOccurrenceClientHttpTest` covers token forwarding, date and timetable validation, mapped `404` responses and timeouts.

## 2. Ticket Rules & Accepted History (RF-028 to RF-031)

- [x] 2.1 Enforce the boarding window and validate ticket state, validity and journey balance
  - **Type:** Backend | **Repository:** `DEV/services/ticketing` | **Area:** Ticket rules and validation clock | **Traceability:** RF-024, RF-025, RF-026, RF-028, RF-031 | **Dependencies:** 1.1
  - **Completion:** `TicketValidationRulesTest` covers ten-journey use, expiry, terminal states, daily and monthly activation and preserving stored validity. `PassengerTicketsIntegrationTest` covers derived expiry at read time. `TicketValidationTransactionIntegrationTest.validate_InsideInclusiveTripWindow_Accepts` and `validate_OutsideTripWindow_RejectsWithoutWrites` cover both boarding boundaries and refusals.

- [x] 2.2 Persist accepted validation history and guard concurrent updates and replays
  - **Type:** Backend / Database | **Repository:** `DEV/services/ticketing` | **Area:** Flyway V5, history and acceptance transaction | **Traceability:** RF-028, RF-029, RF-030, RF-031, RF-055, RNF-007, RNF-008 | **Dependencies:** 1.2, 2.1 and existing V4 outbox
  - **Completion:** `TicketCatalogueSeedMigrationTest` verifies the upgrade from V3 with issued tickets intact. `TicketValidationTransactionIntegrationTest` verifies one history row and one event across replay, including after the window closes, key conflicts, second use on the same occurrence, concurrent validation and rollback if staging fails.

## 3. Simulator & Occupancy Integration (RF-032, RF-034, RF-035, RF-036)

- [x] 3.1 Provide the staff validator simulator
  - **Type:** Tooling | **Repository:** `DEV/tools/validator-simulator` | **Area:** Validation CLI | **Traceability:** RF-030, RF-032, RNF-006, RNF-007 | **Dependencies:** 1.2, 2.2
  - **Completion:** `test_validate_ticket.py` verifies the HTTP contract, acceptance and rejection output, original-key reuse after a lost response, service unavailability, redirects and invalid dates.

- [x] 3.2 Publish accepted validations and apply each validation once to occupancy
  - **Type:** Integration | **Repository:** `DEV/services/ticketing`, `DEV/services/core` | **Area:** Outbox publisher and Core occupancy consumer | **Traceability:** RF-034, RF-035, RF-036, RNF-005, RNF-007, RNF-008 | **Dependencies:** 2.2
  - **Completion:** `ValidationOutboxIntegrationTest` covers pending rows during outages or unroutable publication and delivery after recovery. `ValidationAcceptedListenerIntegrationTest` covers event deduplication, further validations on a full trip, listener restart, transient retries and dead-letter handling.

- [x] 3.3 Verify the simulator, My Tickets and occupancy together
  - **Type:** Integration / E2E | **Repository:** `tests/integration` | **Area:** TVL-10 Compose scenario | **Traceability:** RF-024, RF-029, RF-030, RF-031, RF-032, RF-034 to RF-036 | **Dependencies:** 3.1, 3.2
  - **Completion:** Historical runs of `tvl10_validation_occupancy.py` confirmed accepted use visible in My Tickets, replay, duplicate delivery, acceptance when full and broker recovery. The [validation log](../../../.ai/sdd/specs/ticket-validation/validation.md) records the targeted and live HTTP results for the revised boarding window and identifies what remains to rerun end to end.

## 4. Documentation & Requirements Traceability

- [x] 4.1 Document the merged validation flow in OpenSpec
  - **Type:** Documentation | **Repository:** `openspec/changes/ticket-validation` | **Area:** Proposal, design, delta spec and task evidence | **Traceability:** RF-025 to RF-032, RF-034 to RF-036, RNF-005, RNF-007, RNF-008 | **Dependencies:** 1.1 to 3.3
  - **Completion:** `openspec validate ticket-validation --strict` passes. The [validation log](../../../.ai/sdd/specs/ticket-validation/validation.md) and [interaction log](../../../.ai/sdd/specs/ticket-validation/ai-interaction-log.md) retain the evidence for PR #15 and the OpenSpec work.
