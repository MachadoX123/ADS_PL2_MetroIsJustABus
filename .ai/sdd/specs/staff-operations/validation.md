# Validation — staff operations

## Scope and traceability

NET-S01 was the first PL7 acceptance target. RF-048 was verified through the Core API, staff dashboard and public network views. The authorization evidence for this increment covers the network endpoints and route.

| Requirement / scenario | Tasks | Code location | Test identifier | Final result |
|---|---|---|---|---|
| STAFF-S01, network APIs | OPS-01 | `StaffNetworkIntegrationTest` | `network_guestAndPassengerReceiveUnauthorizedAndForbidden_keepsPublicReadsAvailable` | Pass |
| STAFF-S01, guest routes | OPS-01 | `staff-rbac.spec.ts` | `visitStaffRoute_unauthenticatedVisitor_displaysNotFoundWithoutRedirect` | Pass |
| STAFF-S01, passenger routes | OPS-01 | `staff-rbac.spec.ts` | `visitStaffRoute_authenticatedPassenger_displaysNotFoundAndApiReturns403` | Pass |
| RF-048, NET-S01 | OPS-02 | `StaffNetworkIntegrationTest` | `migration_upgradeFromV16_keepsStopsActiveAndPreservesRouteLinks` | Pass |
| RF-048, NET-S01 | OPS-02 | `StaffNetworkIntegrationTest` | `network_createEditAndDeactivate_keepsIdsAndFiltersPublicReads` | Pass |
| RF-048, NET-S01 and NET-S03 | OPS-02 | `StaffNetworkIntegrationTest` | `updateLine_reactivateWithIncompatibleTrip_keepsLineInactiveUntilRouteIsRepaired` | Pass |
| RF-048, NET-S04 | OPS-02 | `StaffNetworkIntegrationTest` | `updateStop_activeLineUsesSharedStop_rejectsDeactivationUntilLineReferencesAreRemoved` | Pass |
| RF-048, NET-S02 | OPS-03 | `StaffNetworkIntegrationTest` | `replaceRoute_compatibleLegacyInboundTrip_savesRequestedOrderAndPreservesTrip` | Pass |
| RF-048, NET-S03 | OPS-03 | `StaffNetworkIntegrationTest` | `replaceRoute_activeTripConflict_rollsBackAndAllowsRetryAfterScheduleIsInactive` | Pass |
| RF-048, NET-S03 | OPS-03 | `StaffNetworkIntegrationTest` | `replaceRoute_invalidInput_rejectsWithoutPartiallyReplacingTheRoute` | Pass |
| RF-048, NET-S02 and NET-S04 | OPS-03 | `StaffNetworkIntegrationTest` | `network_concurrentRouteAndStopWrites_neverPublishesAnInactiveStop` | Pass |
| STAFF-S01, dashboard entry | OPS-04 | `StaffDashboard.test.tsx` | `render_staffOverviewResolved_displaysOperationalSections` | Pass |
| RF-048, NET-S03 | OPS-04 | `StaffNetworkPage.test.tsx` | `saveRoute_activeTripConflict_showsAffectedTripAndRetainsDraft` | Pass |
| RF-048, NET-S01, NET-S02 and NET-S04 | OPS-04 | `staff-network.spec.ts` | `network_staffSavesRoute_passengerSeesUpdatedOrder` | Pass |
| STAFF-S01, timetable APIs | OPS-01 | `StaffTimetableIntegrationTest` | `timetable_guestAndPassengerReceiveUnauthorizedAndForbidden_staffCanRead` | Pass |
| RF-049, PLAN-S01 | OPS-05 | `StaffTimetableIntegrationTest` | `timetable_createAndEditScheduleAndTrip_publishesRevisedTimesAndCapacity` | Pass |
| RF-049, PLAN-S02 | OPS-06 | `StaffTimetableIntegrationTest` | `updateTrip_invalidParentOrStopOrder_preservesPublishedTrip` | Pass |
| RF-049, PLAN-S03 | OPS-06 | `StaffTimetableIntegrationTest` | `updateTrip_legacyInboundTimeEdit_preservesStopSequenceAndVisitIdentity` | Pass |
| RF-049, PLAN-S04 | OPS-06 | `StaffTimetableIntegrationTest` | `timetable_deactivateTripOrSchedule_hidesServiceAndPreservesHistory` | Pass |
| RF-049, PLAN-S04 | OPS-06 | `StaffTimetableIntegrationTest` | `migration_upgradeFromV17_defaultActiveAndPreservesDatedOccurrence` | Pass |
| RF-049, PLAN-S02 and RF-048, NET-S03 | OPS-06 | `StaffTimetableIntegrationTest` | `timetable_concurrentRouteAndTripWrites_keepsRouteAndTripsCompatible` | Pass |
| RF-049, PLAN-S05 | OPS-07 | `StaffTimetableIntegrationTest` | `updateCapacity_existingOperation_updatesStaffAndPublicViewsWithFullStatus` | Pass |
| RF-049, PLAN-S01, PLAN-S04, PLAN-S05 and RF-048, NET-S03 | OPS-07 | `staff-timetable.spec.ts` | `timetable_staffUpdatesTripAndResolvesRouteConflict_updatesPublicService` | Pass |
| RF-050, CAT-S01–CAT-S03 | OPS-08–OPS-10 | Ticketing and Frontend | Pending test derivation | Pending |
| RF-051, DIS-S01 | OPS-11 | Existing Core and Frontend workflow | Pending regression verification | Pending |
| RF-052, REP-S01–REP-S03 | OPS-12–OPS-15 | Core, Ticketing and Frontend | Pending test derivation | Pending PR #15 integration |
| RF-053, PROP-S01–PROP-S03 | OPS-16–OPS-18 | Core, Ticketing, Frontend and Notifications | Pending test derivation | Pending issue #19 integration |
| STAFF-S01, later operational endpoints | OPS-01 | Core, Ticketing and Frontend | Pending test derivation | Pending |

## Execution evidence

Working tree baseline: `4532011`. The application test suites ran from disposable copies of that commit using Docker context `default`. The checked-in code was identical to the tested baseline when preparing the proposal.

| Check | Command in the working directory or container | Result |
|---|---|---|
| OpenSpec 2.3.0 | `openspec status --change staff-operations` and `openspec validate staff-operations --strict` | All four planning artifacts present. Strict validation passed. |
| PL6 traceability | Compare scenario IDs in the spec with the task references. | All 20 scenarios map to the 19 planned tasks. |
| Core baseline | `mvn -B verify` in Maven 3.9 / Java 21 | 204 tests passed. |
| Ticketing baseline | `mvn -B verify` in Maven 3.9 / Java 21 | 160 tests passed. |
| Frontend baseline | `npm ci`, `npm run lint -- --max-warnings=0`, `npm run test:unit` and `npm run build` in Node 20 | Lint and build passed. 92 tests passed. |

### RF-048

| Check | Command in the working directory or container | Observed result |
|---|---|---|
| Initial Core tests | `mvn -o -B -Dtest=StaffNetworkIntegrationTest test` on the PL6 baseline with the first seven acceptance tests | Seven expected failures. Staff network calls reached the baseline error handler because the routes were absent. |
| Final Core suite | `mvn -o -B verify` in Maven 3.9 / Java 21 with PostgreSQL and RabbitMQ Testcontainers | 213 passed, including nine RF-048 integration tests and the Flyway V16 to V17 upgrade. |
| Final frontend suite | `npm run lint -- --max-warnings=0`, `npm run test:unit` and `npm run build` in Node 20 | Lint and build passed. 93 Vitest tests passed. |
| Browser checks | `npx playwright test staff-network.spec.ts staff-rbac.spec.ts network-consultation.spec.ts --project=chromium --workers=1 --reporter=list` with `BASE_URL=http://nginx` | 15 passed in the isolated Compose project. |

The integration run exposed a PostgreSQL enum comparison error in the public schedule-by-condition query. The query now compares the enum names and the test checks a published line and the same line after deactivation. The browser role test now waits for session verification before navigating between protected routes.

The local Docker image build stopped at the unavailable Docker Desktop credential helper. The isolated Compose run used the verified Core JAR and frontend build as read-only mounts in the cached runtime images.

### RF-049

| Check | Command in the working directory or container | Observed result |
|---|---|---|
| Initial Core test | `mvn -o -B -Dtest=StaffTimetableIntegrationTest test` before implementation | PLAN-S01 failed on the missing POST route. |
| Final Core suite | `mvn -o -B verify` in Maven 3.9 / Java 21 with PostgreSQL and RabbitMQ Testcontainers | 221 passed, including eight timetable tests and the Flyway V17 to V18 upgrade. |
| Final frontend suite | `npm run lint -- --max-warnings=0`, `npm run test:unit` and `npm run build` in Node 20 | Lint and build passed. 93 Vitest tests passed. |
| Browser checks | `npx playwright test staff-timetable.spec.ts staff-network.spec.ts staff-rbac.spec.ts network-consultation.spec.ts --project=chromium --workers=1 --reporter=list` with `BASE_URL=http://nginx` | 16 passed in the isolated Compose project using the compiled Core and frontend artifacts. |

The browser scenario opened the trip identified by the route conflict in a new tab. Changing the trip's active status allowed the original draft to be saved and removed the trip from the public schedule. A concurrent PostgreSQL test verified that either the route or the trip write returns an error when the two would produce an incompatible timetable.

## AI assistance and human decisions

The user confirmed that staff resolve incompatible trips before applying a route change. The specification keeps the existing trip sequence when only timing or metadata changes, including seeded inbound examples. See the [critical review](review.md) for additional findings.

## Remaining verification

RF-050 adds staff management of the ticket catalogue. The group-wide Compose and Playwright scenarios still depend on the merged validation and notification changes before the PR is promoted.
