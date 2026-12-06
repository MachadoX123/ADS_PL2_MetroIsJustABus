# Specification Review — Ticket Validation

**Branch** `14-feat-ticket-validation`  
**Issue** #14  
**Phase** PL6 — Part 5  
**Status** AI-assisted review ready for human review  
**Baseline** Main at `096623d`, the supplied PR #13 draft, and the feature [requirements](requirements.md), [design](design.md) and [tasks](tasks.md).

This review uses the official project statement, pp. 7–8, the [team requirements](../../../../REQ/REQUISITOS.md) and the [repository steering](../../../steering/conventions.md). The dispositions below are review recommendations. The team still needs to confirm the open design and policy choices. Implementation and test execution belong to PL7.

## 1. Review findings and decisions

| Finding | Identified by | Decision | Justification and follow-up |
|---|---|---|---|
| RV-01 — The draft resolver establishes a stable identity for a planned trip and date. It checks that the planned trip exists and currently permits creation for any supplied date. | AI, draft SQL and design review | **Defer** the applicable calendar rule and endpoint ownership. | The assignment describes schedules that vary by date and operating conditions. A stable UUID alone does not show that the scheduled service runs on the requested date. Agree whether Core must enforce the schedule for validation requests and which existing data supports that check. Keep the explicit departure service date across midnight and the UUID owned by Core. See TASK-TVL-01 and TASK-TVL-04. |
| RV-02 — The seed catalogue uses the same `FIRST_ACCEPTED_VALIDATION` policy for daily and monthly passes. It supplies no maximum duration for the journey-limited tickets. | AI, Flyway V3 and RF-018/RF-026 comparison | **Defer** the unresolved validity parameters. **Accept** the 24-hour daily rule. | RF-018 gives the daily duration and RF-026 starts pass validity at first accepted use. Confirm the maximum duration and its anchor for limited-journey tickets, including pre-existing tickets with a null expiry. Confirm the monthly calculation and time zone if a calendar rule is used. Use an explicit mapping or policy configuration to distinguish pass durations. Add the approved boundary cases to TASK-TVL-05 and TASK-TVL-09. |
| RV-03 — A ticket can fail the expiry check while My Tickets still displays its last persisted state. | AI, ticket lifecycle and read-path review | **Defer** when and how `EXPIRADO` becomes visible. | Design §3 proposes rejection at the expiry instant but leaves the read behaviour pending. Decide whether My Tickets derives expiry at read time or reads a persisted transition. Verify the RF-024/RF-025/RF-026 behaviour with a fixed clock. See TASK-TVL-01, TASK-TVL-05 and TASK-TVL-09. |
| RV-04 — The simulator's staff identity, CLI and HTTP replay codes are proposed choices. | AI, requirement provenance and API review | **Reject** treating them as mandated. **Defer** final contract approval. | RF-032 specifies a simulator that calls the API. RNF-007 requires the key and duplicate protection. Existing staff JWT support provides a possible implementation, subject to authorisation review. Settle the role, accepted replay status, changed-payload conflict and treatment of rejected keys before locking those assertions into TASK-TVL-07 and TASK-TVL-08. |
| RV-05 — The current scenarios check Core unavailability before acceptance, and redelivery after success. They omit the recovery of a committed event while RabbitMQ is temporarily down. | AI, scenario and failure-path review | **Accept** adding integration coverage. | RNF-005/RNF-008 and design §4 require queued events to survive temporary unavailability. Add a TASK-TVL-10 check where the API accepts with Core reachable and RabbitMQ unavailable, the accepted ticket update and pending event survive, and the Core count increases once after RabbitMQ returns. An outbox fixture alone cannot prove transaction-to-occupancy integration. |
| RV-06 — The full-trip scenario has an observable outcome but its direct rule is absent from the feature requirement sources. | AI, traceability review | **Accept** the direct RF-036 mapping. | RF-036 explicitly says full trips still accept validations. Link it to REQ-TVL-01 and TVL-11 during the next spec update. Verify that acceptance and occupancy remain correct without adding any capacity management responsibility to Ticketing. |
| RV-07 — The first-slice baseline can fail at the missing route before reaching the future history-table assertions. | AI, tasks and test-first review | **Accept** one executable baseline and progressive assertions. | TASK-TVL-02 should run an observable API contract test with the existing harness. Add real history and outbox checks as migrations become available. PL7 evidence should distinguish an observed behaviour failure from an unavailable database, a compilation error or a disconnected fixture. |

### PL7 follow-up to RV-02 and RV-03

A minimal Ticketing increment implements provisional defaults of 365 fixed days from issuance for journey tickets without a stored expiry and 30 fixed days from first acceptance for monthly passes. My Tickets derives `EXPIRADO` on read for elapsed `COMPRADO`/`ATIVO` tickets and returns the effective deadline. Stored expiry and terminal states retain precedence. These are implementation proposals, not approved team decisions; the original PL6 findings remain historical. The new regression results must be recorded after execution. At that checkpoint, RV-01 and RV-04 remained open. The calendar follow-up below addresses the weekly schedule portion of RV-01.

### PR #15 calendar follow-up (2026-12-06)

The review found that a planned trip could be validated for a date outside its weekly schedule, including trips attached to inactive schedules or lines. The Core endpoint used by Ticketing now checks the active weekly schedule before resolving an occurrence. The audit also found that the date-scoped occupancy query includes trips from other weekdays. That finding belongs to RF-037. Holiday and special calendars and cancellation scope remain open decisions.

The PR now proposes a window for new validations, from 15 minutes before scheduled departure to 30 minutes after scheduled arrival. The Core records planned stop times and lacks a real arrival timestamp. The margins are a proposed project policy for review. The Ticketing transaction applies the window using the server clock.

## 2. Traceability matrix

Statement passages are paraphrased. Team requirements supply the more specific rules and constraints.

| Origin in the project statement and team requirements | Feature requirement | Design element | Implementation and test tasks | Observable criterion |
|---|---|---|---|---|
| P. 7, validation at point of use and scheduled operations. RF-027, RF-036. | REQ-TVL-01 | §2 validation API and Core resolution. §3 capacity-independent verdict. | TASK-TVL-02, TASK-TVL-04, TASK-TVL-07, TASK-TVL-10 | TVL-01 returns acceptance. TVL-07 preserves the departure occurrence across midnight. TVL-11 accepts an eligible ticket at capacity. |
| P. 7, validity depends on type, state, prior use and time. RF-028. | REQ-TVL-02 | §3 policy and uniqueness by ticket and occurrence. §4 eligibility check. | TASK-TVL-04, TASK-TVL-05, TASK-TVL-06, TASK-TVL-09 | TVL-04 returns a reason for each ineligible state. TVL-06 and TVL-07 reject further use of the same occurrence and preserve the balance. |
| Pp. 7–8, record successful validations and preserve relevant history. RF-029, RF-055. | REQ-TVL-03 | §2 outcome and errors. §3 accepted history. | TASK-TVL-02, TASK-TVL-03, TASK-TVL-06, TASK-TVL-07 | TVL-01 stores one validation with the ticket, occurrence, instant and outcome. TVL-04 returns a rejection reason without a new accepted record. |
| P. 8, repeated operations must avoid duplicate validation records. RF-028, RF-030, RNF-007. | REQ-TVL-04 | §2 idempotency key. §§3–4 unique constraints, ticket lock and replay. | TASK-TVL-03, TASK-TVL-06, TASK-TVL-07, TASK-TVL-09, TASK-TVL-10 | TVL-05 leaves a single validation, single event and single debit. TVL-06 rejects repeat use under a fresh key. TVL-10 leaves one occupancy increment. |
| P. 7, ticket types, allowed journeys and time-bound validity. RF-018, RF-025, RF-026, RF-031. | REQ-TVL-05 | §3 ticket updates, remaining journeys and pass activation. | TASK-TVL-02, TASK-TVL-05, TASK-TVL-06, TASK-TVL-09 | TVL-01 exhausts a one-journey ticket. TVL-02 leaves nine journeys. TVL-03 starts a 24-hour window and preserves it on later use. Exact monthly and maximum validity boundary assertions depend on RV-02. |
| P. 7, validate when a ticket is used. RF-032 specifies the simulator. | REQ-TVL-06 | §1 simulator and §2 validation API. | TASK-TVL-08, TASK-TVL-10 | TVL-08 displays both the acceptance and the reason for refusal returned by the real HTTP API. |
| P. 8, handle component outages and communication failures. RNF-005, AS-17. | REQ-TVL-07 | §2 Core failure response. §4 refusal before ticket writes. | TASK-TVL-04, TASK-TVL-07, TASK-TVL-09 | TVL-09 reports service failure and preserves ticket state, validation history and outbox. Induce the outage at the occurrence call to isolate this path from authentication failure. |
| Pp. 7–8, validations affect occupancy and components exchange events with duplicate protection. RF-034, RF-035, RF-036, RNF-007, RNF-008. | REQ-TVL-08 | §§3–4 transaction, outbox and event identity. | TASK-TVL-03, TASK-TVL-06, TASK-TVL-09, TASK-TVL-10 | TVL-05 stages one event. TVL-10 increments occupancy once despite redelivery. TVL-11 increases occupancy even at capacity. A staging failure rolls back the accepted writes. RV-05 adds the temporary broker outage case. |

## 3. Testability challenge — REQ-TVL-04

These cases derive from the requirement's permanent effects and apply independently of the final HTTP replay status. Each starts with an eligible ticket with at least two journeys remaining and no prior validation on the selected occurrence.

```gherkin
Scenario: Retry the original request after losing the first response
  Given the original validation committed with a known idempotency key
  And the validator did not receive the response
  When the validator sends the same payload with the same key
  Then the stored accepted validation ID and instant remain unchanged
  And exactly one journey has been consumed
  And exactly one accepted event exists for that validation ID

Scenario: Attempt the same occurrence under a different key
  Given an accepted validation already exists for the ticket and occurrence
  When the validator sends a new request for that ticket and occurrence with a fresh key
  Then the validator receives a rejection reason
  And the journey balance and the accepted validation count remain unchanged
  And no additional event is staged

Scenario: Submit two identical requests concurrently
  Given two requests carry the same ticket, occurrence and idempotency key
  When the requests reach the validation endpoint concurrently
  Then the committed history contains one accepted validation for that occurrence
  And the journey balance is reduced by exactly one
  And one event is staged with the accepted validation's ID
```

The requirements determine the duplicate protection and persisted effects. The exact replay status, the error code for a changed payload and whether rejected requests reserve a key are still proposals in design §2 and §4. Exact HTTP assertions for those cases depend on RV-04.
