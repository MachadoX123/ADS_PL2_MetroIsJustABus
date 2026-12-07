# Implementation and validation tasks

The checklist records the work delivered by PRs #13 and #15. Scenario IDs carry over from the [SDD requirements](../../../.ai/sdd/specs/trip-occupancy-and-capacity/requirements.md). The [SDD task catalogue](../../../.ai/sdd/specs/trip-occupancy-and-capacity/tasks.md) and [validation log](../../../.ai/sdd/specs/trip-occupancy-and-capacity/validation.md) map them to individual tests and execution evidence.

## 1. Capacity and occurrences

- [x] 1.1 Persist and protect planned trip capacity
  - **Type** Backend and integration testing · **Repository** `DEV/services/core` · **Area** Capacity API and persistence · **Traceability** RF-033, CAP-S1–CAP-S5, CAP-T2 · **Dependencies** Network and schedule model.
  - **Completion** `PlannedTripCapacityIntegrationTest` verifies staff access, persistence, no-op updates, valid capacity inputs and parent checks.
- [x] 1.2 Resolve dated occurrences and retain occupancy records
  - **Type** Backend and migration testing · **Repository** `DEV/services/core` · **Area** Occurrence and validation records · **Traceability** RF-034, OCC-S1–OCC-S7, CAP-T6, CAP-T14 · **Dependencies** 1.1 and the #15 timetable contract.
  - **Completion** `TripOccupancyIntegrationTest` verifies counting, concurrent requests, data retention and the V15 upgrade. `TripOccurrenceControllerTest` verifies dated resolution, including passage across midnight, staff authorization and scheduled service checks.

## 2. Validation events and full status

- [x] 2.1 Publish and consume accepted validations with retry and deduplication
  - **Type** Backend and integration testing · **Repository** `DEV/services/ticketing`, `DEV/services/core` · **Area** Validation outbox and RabbitMQ consumer · **Traceability** RF-035, EVT-S1–EVT-S5, CAP-T8 · **Dependencies** 1.2 and accepted validations from #15.
  - **Completion** `ValidationOutboxIntegrationTest` verifies rollback and delivery recovery. `ValidationAcceptedListenerIntegrationTest` verifies distinct counts, retry, dead-lettering and replay.
- [x] 2.2 Show full status while counting further acceptances
  - **Type** Backend and integration testing · **Repository** `DEV/services/core` · **Area** Occupancy status · **Traceability** RF-036, FULL-S1–FULL-S6, CAP-T10 · **Dependencies** 1.1, 1.2, 2.1.
  - **Completion** `TripOccupancyIntegrationTest` covers the capacity boundary, unconfigured capacity and changes to capacity. `consume_whenOccurrenceBecomesFull_recordsFurtherDistinctValidations` verifies counting above the limit.

## 3. Passenger and staff consultation

- [x] 3.1 Expose availability and role-specific daily counts
  - **Type** Backend and integration testing · **Repository** `DEV/services/core` · **Area** Public and staff queries · **Traceability** RF-014, RF-037, VIS-S1–VIS-S4, CAP-T12 · **Dependencies** 1.2 and 2.2.
  - **Completion** `TripOccupancyQueryIntegrationTest` verifies Lisbon date boundaries, historical reads for staff, missing occurrence data, and the public response fields.
- [x] 3.2 Link the staff dashboard and update the schedules view
  - **Type** Frontend and browser testing · **Repository** `DEV/frontend` · **Area** Dashboard, timetable and capacity editor · **Traceability** RF-014, RF-033, RF-037, CAP-S6–CAP-S7, VIS-S5–VIS-S7, CAP-T3, CAP-T4, CAP-T13, CAP-T15 · **Dependencies** 1.1 and 3.1.
  - **Completion** `LineSchedules.test.tsx` and `StaffDashboard.test.tsx` verify role and date behavior and navigation. The recorded Chromium scenarios verify capacity persistence and the staff dashboard journey through Compose.
- [x] 3.3 Verify the complete acceptance-to-occupancy flow
  - **Type** System testing · **Repository** `tests/integration` · **Area** Ticketing, RabbitMQ and Core · **Traceability** RF-034–RF-037, OCC-S2, EVT-S1–EVT-S3, FULL-S6, CAP-T14, TVL-10 · **Dependencies** 1.2, 2.1 and 3.1.
  - **Completion** Historical `tvl10_validation_occupancy.py` evidence verifies real ticket acceptance, preserved count on replay and additional consumption after a RabbitMQ outage.

## 4. Documentation and traceability

- [x] 4.1 Document the merged capability and verify the OpenSpec artifacts
  - **Type** Documentation and regression verification · **Repository** `openspec/changes/trip-occupancy-and-capacity` · **Area** Proposal, design, delta spec and task evidence · **Traceability** RF-014, RF-033–RF-037 · **Dependencies** 1.1–3.3.
  - **Completion** Strict OpenSpec validation and scenario traceability checks pass. The feature validation log distinguishes the focused tests run against the merged baseline from historical browser and TVL-10 evidence.

## Workflow follow-up

- Archive the change following the [OpenSpec procedure](../../../PROC/openspec.md) after the documentation PR merges.
