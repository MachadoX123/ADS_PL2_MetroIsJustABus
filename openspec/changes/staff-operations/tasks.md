# Tasks

Each task is scoped to at most two hours. IDs refer to the scenarios in the delta spec. Derive and run the acceptance tests before production code for each increment. Record their final identifiers and evidence in `.ai/sdd/specs/staff-operations/validation.md`.

## 1. Network and staff access

- [ ] **OPS-01 — Staff authorization** · Type: test · Area: Core, Ticketing and Frontend · Trace: STAFF-S01 · Depends on: specification review. Verify the status codes and route guards across the group. RF-048 and RF-049 passed `network_guestAndPassengerReceiveUnauthorizedAndForbidden_keepsPublicReadsAvailable`, `timetable_guestAndPassengerReceiveUnauthorizedAndForbidden_staffCanRead`, `visitStaffRoute_unauthenticatedVisitor_displaysNotFoundWithoutRedirect` and `visitStaffRoute_authenticatedPassenger_displaysNotFoundAndApiReturns403`.
- [x] **OPS-02 — Network lifecycle** · Type: migration and backend · Area: Core · Trace: RF-048, NET-S01, NET-S04 · Depends on: OPS-01 for Core network access. Added the active flag and the staff line and stop operations. Passed `migration_upgradeFromV16_keepsStopsActiveAndPreservesRouteLinks`, `network_createEditAndDeactivate_keepsIdsAndFiltersPublicReads`, `updateLine_reactivateWithIncompatibleTrip_keepsLineInactiveUntilRouteIsRepaired` and `updateStop_activeLineUsesSharedStop_rejectsDeactivationUntilLineReferencesAreRemoved`.
- [x] **OPS-03 — Ordered stops** · Type: backend · Area: Core · Trace: RF-048, NET-S02, NET-S03 · Depends on: OPS-02. Replaced the route transactionally with conflict details. Passed `replaceRoute_compatibleLegacyInboundTrip_savesRequestedOrderAndPreservesTrip`, `replaceRoute_activeTripConflict_rollsBackAndAllowsRetryAfterScheduleIsInactive`, `replaceRoute_invalidInput_rejectsWithoutPartiallyReplacingTheRoute` and `network_concurrentRouteAndStopWrites_neverPublishesAnInactiveStop`.
- [x] **OPS-04 — Network workspace** · Type: frontend · Area: Frontend · Trace: STAFF-S01, NET-S01–NET-S04 · Depends on: OPS-02, OPS-03. Linked the dashboard and implemented line, stop and sequence forms. Passed `render_staffOverviewResolved_displaysOperationalSections`, `saveRoute_activeTripConflict_showsAffectedTripAndRetainsDraft` and `network_staffSavesRoute_passengerSeesUpdatedOrder`.

## 2. Schedules and planned trips

- [x] **OPS-05 — Schedule management** · Type: backend · Area: Core · Trace: RF-049, PLAN-S01, PLAN-S04 · Depends on: OPS-02. Added staff schedule operations scoped to the owning line. Passed `timetable_createAndEditScheduleAndTrip_publishesRevisedTimesAndCapacity`.
- [x] **OPS-06 — Planned trip operations** · Type: migration and backend · Area: Core · Trace: RF-049, PLAN-S01–PLAN-S04 · Depends on: OPS-03, OPS-05. Added the trip active flag and transactional stop times. Passed `migration_upgradeFromV17_defaultActiveAndPreservesDatedOccurrence`, `updateTrip_invalidParentOrStopOrder_preservesPublishedTrip`, `updateTrip_legacyInboundTimeEdit_preservesStopSequenceAndVisitIdentity`, `timetable_deactivateTripOrSchedule_hidesServiceAndPreservesHistory` and `timetable_concurrentRouteAndTripWrites_keepsRouteAndTripsCompatible`.
- [x] **OPS-07 — Timetable workspace** · Type: frontend · Area: Frontend and Core · Trace: STAFF-S01, PLAN-S01, PLAN-S03–PLAN-S05 · Depends on: OPS-04, OPS-05, OPS-06. Added the staff forms, conflict navigation and shared capacity editor. Passed `updateCapacity_existingOperation_updatesStaffAndPublicViewsWithFullStatus` and `timetable_staffUpdatesTripAndResolvesRouteConflict_updatesPublicService`.

## 3. Catalogue and disruption workflow

- [ ] **OPS-08 — Catalogue edits** · Type: backend · Area: Ticketing · Trace: RF-019, RF-050, CAT-S01, CAT-S03 · Depends on: OPS-01. Add staff list and patch endpoints for the four supported types. Verify field validation, public visibility and availability.
- [ ] **OPS-09 — Purchase snapshot regression** · Type: integration test · Area: Ticketing · Trace: RF-050, CAT-S02 · Depends on: OPS-08. Verify old and new purchases with a fare change between claim and retry, including issuance and availability.
- [ ] **OPS-10 — Catalogue workspace** · Type: frontend · Area: Frontend · Trace: STAFF-S01, CAT-S01, CAT-S03 · Depends on: OPS-08. Activate the dashboard link, display all four types and verify success and invalid-field feedback.
- [ ] **OPS-11 — Disruption regression** · Type: system test · Area: Core and Frontend · Trace: RF-051, DIS-S01 · Depends on: OPS-01 and merged PR #17. Exercise the existing dashboard workflow through registration, update, resolution and role checks. Reuse existing coverage and fill verified gaps only.

## 4. Validation activity

- [ ] **OPS-12 — Historical line membership** · Type: backend and integration test · Area: Core · Trace: RF-052, REP-S02 · Depends on: OPS-06. Return all planned trip IDs for a staff-selected line and verify filtering includes inactive trips.
- [ ] **OPS-13 — Validation activity read model** · Type: backend and integration test · Area: Ticketing · Trace: RF-052, REP-S01, REP-S02 · Depends on: OPS-12 and PR #15. Query the actual accepted validations with the four filters and deterministic pagination. Verify totals, distinct ticket counts and cutoff boundaries on persisted data.
- [ ] **OPS-14 — Protected report API** · Type: backend and integration test · Area: Ticketing · Trace: STAFF-S01, REP-S01–REP-S03 · Depends on: OPS-12, OPS-13. Expose activity and counts through the staff API. Verify the authenticated Core lookup, valid empty pages, invalid input and dependency failure.
- [ ] **OPS-15 — Report workspace** · Type: frontend · Area: Frontend · Trace: STAFF-S01, REP-S01–REP-S03 · Depends on: OPS-10, OPS-14. Add the dashboard entry, filter controls, totals and paginated activity. Verify data, empty and error states.

## 5. Passenger propagation and integrated validation

- [ ] **OPS-16 — Public data refresh** · Type: frontend and system test · Area: Core, Ticketing and Frontend · Trace: RF-053, PROP-S01 · Depends on: OPS-04, OPS-07, OPS-10, OPS-11. Verify that the passenger queries show graph, timetable, capacity, catalogue and disruption changes after refetch.
- [ ] **OPS-17 — Event producer integration** · Type: backend and integration test · Area: Core and Notifications · Trace: RF-053, PROP-S02, PROP-S03 · Depends on: OPS-06, OPS-11 and the delivery contract from issue #19. Verify the persisted outbox event covers old and new affected targets, and that rollback and no-op edits produce no extra events.
- [ ] **OPS-18 — Delivery and recovery** · Type: system test · Area: Core, RabbitMQ and Notifications · Trace: RF-053, PROP-S02, PROP-S03 · Depends on: OPS-17 and the implementation for issue #19. Verify real delivery and preference filtering, the independent passenger reads during an outage, and deduplication after redelivery.
- [ ] **OPS-19 — End-to-end and release checks** · Type: system test and documentation · Area: Compose, Frontend, Core, Ticketing and OpenSpec · Trace: RF-048–RF-053 · Depends on: OPS-01–OPS-18. Run the staff-to-passenger flows in isolated Compose, exercise an upgrade, capture Maven and frontend results, reconcile requirement statuses and submit the branch for review.

After the feature merges, archive `staff-operations` following `PROC/openspec.md` and record the actual merge state in `REQ/REQUISITOS.md`.
