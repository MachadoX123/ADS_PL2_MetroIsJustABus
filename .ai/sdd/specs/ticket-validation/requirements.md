# Feature Specification: Ticket Validation

**Branch** `14-feat-ticket-validation`  
**Issue** #14  
**Phase** PL6 — Requirements  
**Status** Draft for review

## 1. Scope

The Ticketing service validates an issued ticket at the point of use. A validator simulator calls the validation API for a specific ticket and trip occurrence. The response tells the validator whether the ticket was accepted or why it was rejected.

This feature covers acceptance rules, validation history, ticket state and validity updates, request idempotency, and the simulator. It also connects accepted validations to the existing occupancy work in draft PR #13. Ticketing owns the validation decision and history. Core owns dated trip occurrences and occupancy. A full trip must still accept an otherwise valid ticket.

## 2. User stories

- As a validator, I want to check a ticket for a specific dated trip so that I know whether to accept it.
- As a passenger, I want an accepted validation to update my ticket so that its remaining journeys and validity are accurate.
- As an operations user, I want occupancy to count each accepted validation once so that request retries and message redelivery do not inflate the count.

## 3. Requirements and traceability

The assignment's *Technical Description* requires validation at the point of use and recording successful validations. It also links validation activity to occupancy and calls for handling duplicate operations. The project requirements below specify how those expectations apply to this feature.

| ID | Requirement | Source |
|---|---|---|
| REQ-TVL-01 | Check an issued ticket for a trip scheduled on the requested departure date and return an accepted or rejected outcome. | RF-005, RF-027, RF-036 |
| REQ-TVL-02 | Reject expired, cancelled or exhausted tickets, tickets outside the applicable validity window, tickets with no journeys remaining where a limit applies, and repeat use of the same ticket on the same occurrence. | RF-028 |
| REQ-TVL-03 | Record every accepted validation with a stable validation ID, the ticket, the dated occurrence, the validation instant and the outcome. Return a reason for rejected validations using the project's API error convention where applicable. | RF-029, RF-055 |
| REQ-TVL-04 | Require an `Idempotency-Key` for validation writes. Repeating a request must leave the original record and ticket update intact. A different key must not allow a second accepted validation for the same ticket and occurrence. | RF-028, RF-030, RNF-007 |
| REQ-TVL-05 | On acceptance, consume one journey for a limited-journey ticket and mark it exhausted once no journeys remain. Start a pass's validity on its first accepted validation and retain that window on later use. Enforce the maximum validity of journey tickets and expose the effective state and deadline in My Tickets. | RF-018, RF-024, RF-025, RF-026, RF-031 |
| REQ-TVL-06 | Provide a simulator that invokes the validation API and displays acceptance or the rejection reason. | RF-032 |
| REQ-TVL-07 | If Core is unavailable when Ticketing needs to resolve the occurrence, reject the request without recording an accepted validation, consuming a journey or activating a pass. | RNF-005, AS-17 |
| REQ-TVL-08 | Stage the accepted-validation event in the same transaction as the validation record and ticket update. Use the Core occurrence UUID and the accepted validation ID so that Core can count it once. | RF-034, RF-035, RNF-007, RNF-008 |

## 4. Integration and open decisions

- Core identifies a dated occurrence by planned trip and service date. The service date is the date of the planned departure, including for validations after midnight. Core checks that the line and schedule are active and that the schedule's weekday matches the departure date.
- PR #15 proposes opening new validations 15 minutes before scheduled departure and closing them 30 minutes after scheduled arrival, inclusive at both limits. The team still needs to confirm the proposed margins. Accepted requests remain replayable after the window.
- Draft PR #13 already defines `ValidationEventOutbox.stageAcceptedValidation(validationId, occurrenceId, correlationId)`. The validation flow should reuse it. An accepted validation changes the ticket and stages the event atomically. Core applies the event asynchronously.
- Confirm the validity durations provisionally implemented for RF-026: 365 days from issuance for journey tickets without a stored expiry and 30 days from first accepted validation for monthly passes. My Tickets projects `EXPIRADO` at read time without persisting a state transition. See design §3; the team has not yet approved these choices.
- Specify the validator's authentication and authorisation, the validation request and response formats, and the behaviour when the same key is reused with a different payload in the design review.

## 5. Acceptance scenarios

```gherkin
Scenario: TVL-01 — Accept a single-journey ticket (REQ-TVL-01, REQ-TVL-03, REQ-TVL-05)
  Given an eligible ticket with one journey left
  And a dated trip occurrence the ticket has not been used on
  When the validator submits a validation with a fresh idempotency key
  Then the response reports acceptance
  And exactly one accepted validation records the ticket, occurrence and instant
  And the ticket has zero journeys remaining and is exhausted

Scenario: TVL-02 — Consume one of several remaining journeys (REQ-TVL-05)
  Given an eligible 10-journey ticket with 10 journeys remaining
  When the validator successfully validates it
  Then the ticket has 9 journeys remaining and is active

Scenario: TVL-03 — Activate a daily pass on first use (REQ-TVL-05)
  Given an eligible daily pass that has never been validated
  When the validator first validates it successfully
  Then its first validation instant is recorded and the pass is active
  And its validity expires 24 hours after that instant
  When the validator successfully uses it on a different occurrence within that window
  Then the original first validation instant and expiry are preserved

Scenario Outline: TVL-04 — Reject an ineligible ticket (REQ-TVL-02, REQ-TVL-03)
  Given a ticket that is <condition>
  When the validator requests validation
  Then the response explains the rejection
  And no accepted validation, journey consumption or accepted event is produced

  Examples:
    | condition                        |
    | expired                          |
    | cancelled                        |
    | exhausted                        |
    | outside its validity window      |
    | out of journeys where applicable |

Scenario: TVL-05 — Handle a retried request (REQ-TVL-04, REQ-TVL-08)
  Given a ticket with remaining journeys and a valid trip occurrence
  When the same validation request is submitted twice with the same idempotency key
  Then only one accepted validation and one outbox event exist for the attempt
  And the ticket has consumed exactly one journey

Scenario: TVL-06 — Reject a second use on the same occurrence (REQ-TVL-02, REQ-TVL-04)
  Given a ticket that already has an accepted validation on this occurrence
  And the ticket still has journeys available
  When the validator submits another validation for that occurrence with a different key
  Then the response explains that the ticket was already used on that occurrence
  And the remaining journeys and number of accepted validations are unchanged

Scenario: TVL-07 — Keep the original occurrence after midnight (REQ-TVL-01, REQ-TVL-02)
  Given a trip occurrence whose planned departure is before midnight
  And the ticket has already been used on that occurrence
  When the validator tries to use the same ticket on that occurrence after midnight
  Then the attempt refers to the original service date
  And the response explains that the ticket was already used on that occurrence

Scenario: TVL-08 — Use the validator simulator (REQ-TVL-06)
  Given the simulator can reach the validation API
  When the operator submits a valid attempt and then an invalid attempt
  Then the simulator displays acceptance and the appropriate rejection reason respectively

Scenario: TVL-09 — Reject when occurrence resolution is unavailable (REQ-TVL-07)
  Given Core is unavailable and the attempt requires occurrence resolution
  When the validator tries to validate an eligible ticket
  Then the response reports the service failure
  And no accepted validation, ticket update or accepted event is persisted

Scenario: TVL-10 — Apply an accepted validation to occupancy once (REQ-TVL-04, REQ-TVL-08)
  Given an eligible ticket and a dated occurrence with known occupancy
  When the simulator makes a successful request through the real validation API
  Then Core eventually reports one additional accepted validation for that occurrence
  When the same request is retried and its event is redelivered
  Then Core still reports just one additional accepted validation

Scenario: TVL-11 — Accept a valid ticket on a full trip (REQ-TVL-01, REQ-TVL-08)
  Given an occurrence that has reached its configured capacity
  And an eligible ticket not yet used on that occurrence
  When the validator submits a valid request
  Then the ticket is accepted and occupancy eventually increases by one
  And the occurrence is still flagged as full

Scenario: TVL-12 — Reject a trip outside its weekly schedule (REQ-TVL-01, REQ-TVL-03, REQ-TVL-08)
  Given an eligible ticket and a trip whose schedule does not apply on the supplied departure date
  When the validator submits a new validation for that date
  Then the simulator reports TRIP_NOT_SCHEDULED
  And no dated occurrence, ticket debit, validation record or accepted event is created

Scenario: TVL-13 — Validate within the scheduled trip window (REQ-TVL-01, REQ-TVL-03, REQ-TVL-04, REQ-TVL-08)
  Given an eligible ticket and a trip with scheduled departures and arrivals for the supplied service date
  When the validator submits a new validation at either limit or within the window
  Then Ticketing accepts the attempt and records it for the original service date
  When the validator submits a new attempt outside the window
  Then Ticketing returns TRIP_VALIDATION_TOO_EARLY or TRIP_VALIDATION_TOO_LATE
  And no ticket debit, validation record or accepted event is written for that attempt
  When the validator retries an accepted attempt after the window closes
  Then Ticketing returns the original acceptance
```
