# Validation — staff operations

## Scope and traceability

NET-S01 was the first PL7 acceptance target. RF-048 was verified through the Core API, staff dashboard and public network views. The authorization evidence for this increment covers the network endpoints and route.

| Requirement / scenario | Tasks | Code location | Test identifier | Final result |
|---|---|---|---|---|
| STAFF-S01, network APIs | OPS-01 | `StaffNetworkIntegrationTest` | `network_guestAndPassengerReceiveUnauthorizedAndForbidden_keepsPublicReadsAvailable` | Pass |
| STAFF-S01, guest routes | OPS-01 | `staff-rbac.spec.ts` | `visitStaffRoute_unauthenticatedVisitor_displaysNotFoundWithoutRedirect` | Pass |
| STAFF-S01, passenger routes | OPS-01 | `staff-rbac.spec.ts` | `visitStaffRoute_authenticatedPassenger_displaysNotFoundAndApiReturns403` | Pass |
| RF-048, NET-S01 | OPS-02 | `StaffNetworkIntegrationTest` | `migration_upgradeFromV17_keepsStopsActiveAndPreservesRouteLinks` | Pass |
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
| RF-049, PLAN-S04 | OPS-06 | `StaffTimetableIntegrationTest` | `migration_upgradeFromV18_defaultActiveAndPreservesDatedOccurrence` | Pass |
| RF-049, PLAN-S04 and RF-052, REP-S02 | OPS-06, OPS-12 | `StaffTimetableIntegrationTest` | `resolveScheduledOccurrence_retiredTrip_rejectsNewValidationAndKeepsOccupancy` | Pass |
| RF-049, PLAN-S02 and RF-048, NET-S03 | OPS-06 | `StaffTimetableIntegrationTest` | `timetable_concurrentRouteAndTripWrites_keepsRouteAndTripsCompatible` | Pass |
| RF-049, PLAN-S05 | OPS-07 | `StaffTimetableIntegrationTest` | `updateCapacity_existingOperation_updatesStaffAndPublicViewsWithFullStatus` | Pass |
| RF-049, PLAN-S01, PLAN-S04, PLAN-S05 and RF-048, NET-S03 | OPS-07 | `staff-timetable.spec.ts` | `timetable_staffUpdatesTripAndResolvesRouteConflict_updatesPublicService` | Pass |
| RF-019, RF-050, CAT-S01 | OPS-08 | `StaffTicketCatalogueIntegrationTest` | `updateType_staffEditsAndRestoresAvailability_refetchShowsSavedType` | Pass |
| RF-050, STAFF-S01 | OPS-08 | `StaffTicketCatalogueIntegrationTest` | `catalogue_guestAndPassengerReceiveUnauthorizedAndForbidden_publicReadsSucceed` | Pass |
| RF-050, CAT-S03 | OPS-08 | `StaffTicketCatalogueIntegrationTest` | `updateType_invalidFields_preserveOriginalEntry` | Pass |
| RF-050, CAT-S01 | OPS-08 | `StaffTicketCatalogueIntegrationTest` | `catalogue_unknownAndLegacyTypes_excludesThemFromStaffManagement` | Pass |
| RF-050, CAT-S01 | OPS-08 | `StaffTicketCatalogueIntegrationTest` | `updateType_concurrentEditsOfDistinctFields_preservesBothChanges` | Pass |
| RF-050, CAT-S02 | OPS-09 | `StaffTicketCatalogueIntegrationTest` | `purchase_staffChangesFareAndAvailability_preservesClaimAndUsesNewFareAfterReactivation` | Pass |
| RF-050, STAFF-S01 | OPS-10 | `StaffDashboard.test.tsx` | `render_staffOverviewResolved_displaysOperationalSections` | Pass |
| RF-050, CAT-S03 | OPS-10 | `StaffTicketCatalogue.test.tsx` | `saveTicketType_serverRejectsEdit_keepsFieldsAndAppliesSuccessfulRetry` | Pass |
| RF-050, CAT-S02 | OPS-10 | `ticketingPages.test.tsx` | `checkout_typeUnavailableAfterClaim_reloadsAndRetriesAtOriginalFare` | Pass |
| RF-050, CAT-S02 | OPS-10 | `ticketingPages.test.tsx` | `checkout_purchaseAmountDiffersFromDisplayedFare_showsRecordedPurchaseAmount` | Pass |
| RF-050, CAT-S01 and CAT-S03 | OPS-10 | `staff-ticket-catalogue.spec.ts` | `catalogue_staffEditsFromDashboard_publicCatalogueReflectsChanges` | Pass |
| RF-051, DIS-S01 | OPS-11 | `disruption-management.spec.ts` | `manageDisruption_staffStartsFromDashboard_editsAndResolves` | Pass |
| RF-051, STAFF-S01 and DIS-S01 | OPS-11 | `disruption-management.spec.ts` | `staffDisruptions_unauthenticated_showsNotFound`, `staffDisruptions_passengerUser_showsNotFound`, `writeDisruption_guestOrPassenger_returns401Or403AndPreservesDisruption` | Pass |
| RF-051, DIS-S01 | OPS-11 | `DisruptionWorkflowIntegrationTest` | `createDisruption_unknownType_returnsValidationError` | Pass |
| RF-051, DIS-S01 | OPS-11 | `disruption-management.spec.ts` | `createDisruption_invalidType_returns400` | Pass |
| RF-051, DIS-S01 | OPS-11 | `DisruptionWorkflowIntegrationTest` | `updateDisruption_resolutionAlreadyInProgress_rejectsEditAndKeepsResolvedState` | Pass |
| RF-051, DIS-S02 | OPS-11 | `DisruptionWorkflowIntegrationTest` | `updateDisruption_invalidEffectivePeriod_preservesTheOriginalWindow`, `updateDisruption_emptyStopSelection_preservesTheExistingStops`, `updateDisruption_reorderedStops_returnsEachNameWithItsStopId` | Pass |
| RF-051, DIS-S02 | OPS-11 | `DisruptionForm.test.tsx` | `submit_lineRetarget_sendsTheNewLineWithScopeAndTypeFixed`, `submit_historicalLineAndUnchangedTime_sendsOnlyTheMessage`, `submit_stopRetarget_rejectsEmptySelectionAndRetainsHistoricalStop`, `submit_tripRetarget_sendsOnlyTheReplacementTripIdentifier`, `submit_periodEdit_checksOrderAndSerializesTheChangedTime`, `submit_failedUpdate_keepsTheDraftForRetry` | Pass |
| RF-052, REP-S02 | OPS-12 | `StaffTimetableIntegrationTest` | `listLineTrips_historicalParentsAndTrips_returnsReferencesWithEffectiveState` | Pass |
| RF-052, REP-S02 and STAFF-S01 | OPS-12 | `StaffTimetableIntegrationTest` | `listLineTrips_guestsPassengersAndUnknownLines_enforcesAccessAndDistinguishesEmptyLine` | Pass |
| RF-052, REP-S01 | OPS-13 | `ValidationActivityIntegrationTest` | `getReport_combinedFiltersAndTiedTimes_preservesBoundariesOrderAndFullTotals` | Pass |
| RF-052, REP-S02 | OPS-13 | `ValidationActivityIntegrationTest` | `getReport_retiredTripAndEmptyIntersection_returnsHistoricalAndEmptyPages` | Pass |
| RF-052, REP-S03 | OPS-14 | `ValidationActivityIntegrationTest` | `getReport_invalidParameters_returnsBadRequestBeforeLookingUpLine`, `getReport_failedLineLookup_returns503AndDistinguishesUnknownLine` | Pass |
| RF-052, STAFF-S01 | OPS-14 | `ValidationActivityIntegrationTest` | `getReport_guestAndPassenger_enforcesStaffAccess` | Pass |
| RF-052, STAFF-S01 | OPS-15 | `StaffDashboard.test.tsx` | `render_staffOverviewResolved_displaysOperationalSections` | Pass |
| RF-052, REP-S01 and REP-S03 | OPS-15 | `reportDates.test.ts` | `defaultReportDates_lisbonDayDiffersFromUtc_returnsSevenCalendarDays`, `reportPeriod_lisbonClockChange_convertsBothMidnightsFor%s`, `reportPeriod_invalidOrReversedDates_returnsNoPeriod` | Pass |
| RF-052, REP-S01–REP-S03 | OPS-15 | `StaffValidationActivityPage.test.tsx` | `applyFilters_historicalTripAndNewLine_appliesUtcFiltersAndResetsPageAndTrip`, `applyFilters_reversedDates_keepsThePreviousReport`, `retryReport_dependencyFailure_recoversToAnEmptyResult` | Pass |
| RF-052, REP-S01 and REP-S02 | OPS-15 | `staff-validation-activity.spec.ts` | `validationActivity_acceptedValidationAfterTripRetirement_appearsInStaffReport` | Pass |
| RF-052, STAFF-S01 | OPS-15 | `staff-rbac.spec.ts` | `visitStaffRoute_unauthenticatedVisitor_displaysNotFoundWithoutRedirect`, `visitStaffRoute_authenticatedPassenger_displaysNotFoundAndApiReturns403` | Pass |
| RF-053, PROP-S01–PROP-S03 | OPS-16–OPS-18 | Core, Ticketing, Frontend and Notifications | Pending test derivation | Pending issue #19 integration |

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

### RF-050

| Check | Command in the working directory or container | Observed result |
|---|---|---|
| Initial Ticketing test | `mvn -o -B -Dtest=StaffTicketCatalogueIntegrationTest#updateType_staffEditsAndRestoresAvailability_refetchShowsSavedType test` before implementation | The staff catalogue GET returned 403 because the route was absent. |
| Final Ticketing suite | `mvn -o -B verify` in Maven 3.9 / Java 21 with PostgreSQL and RabbitMQ Testcontainers | 166 passed, including six RF-050 API and purchase integration tests. |
| Static analysis | `mvn -o -B checkstyle:check` and `mvn -B org.apache.maven.plugins:maven-pmd-plugin:3.26.0:check` | Zero Checkstyle violations. PMD 7.7.0 found the same `CheckResultSet` finding in `ValidationOutboxPublisher` before and after the change. The older PMD 6.55.0 parser cannot analyse Java 21 class files. |
| Final frontend suite | `npm run lint -- --max-warnings=0`, `NODE_OPTIONS=--no-experimental-webstorage npm run test:unit` and `npm run build` on local Node 26 | Lint and build passed. 96 Vitest tests passed. The flag lets JSDOM supply the test storage APIs. |
| Browser checks | `npx playwright test staff-ticket-catalogue.spec.ts staff-rbac.spec.ts ticket-purchase.spec.ts --project=chromium --workers=1 --reporter=list` with `BASE_URL=http://nginx` | Eight passed in isolated Compose. The purchase outage scenario ran separately. |
| Purchase during Notifications outage | `TKP_E2E_NOTIFICATIONS_DOWN=1 npx playwright test ticket-purchase.spec.ts --grep purchase_NotificationsUnavailable --project=chromium` with only Notifications stopped in the same stack | One passed. The gateway confirmed Notifications was unavailable before the purchase. |

Compose used the tested Ticketing JAR and frontend build as read-only mounts. The browser test changed a fare from the dashboard and observed its price and subsequent removal in a separate public session. The PostgreSQL test recovered a claimed purchase after withdrawal, kept the original amount and exercised the new fare after reactivation.

### RF-051

| Check | Command in the working directory or container | Observed result |
|---|---|---|
| Initial browser test | `playwright test disruption-management.spec.ts --grep manageDisruption_staffStartsFromDashboard` on the RF-050 build | The flow reached the disruption detail and failed to find an edit action. |
| Initial Core test | `mvn -o -B -Dtest=DisruptionWorkflowIntegrationTest#updateDisruption_invalidEffectivePeriod_preservesTheOriginalWindow test` before implementation | Editing the start to match the end returned 409 from the database constraint. |
| Final Core suite | `mvn -o -B verify org.apache.maven.plugins:maven-checkstyle-plugin:3.3.1:check` with PostgreSQL and RabbitMQ Testcontainers | 226 passed, including five RF-051 tests. Checkstyle reported zero violations. |
| Final frontend suite | `npm run lint -- --max-warnings=0`, `NODE_OPTIONS=--no-experimental-webstorage npm run test:unit` and `npm run build` on local Node 26 | Lint and build passed. 102 Vitest tests passed. |
| Browser checks | Chromium Playwright with `BASE_URL=http://nginx` and one worker for disruption management, staff RBAC, network, timetable, ticket catalogue and public network consultation | 33 passed in isolated Compose with the verified Core JAR and frontend build mounted read-only. |

The browser regression exposed a login verification request that was aborted by hard navigation in the tests. The tests now wait for the real session check. It also exposed an HTTP 500 response for invalid disruption types. The disruption controller now maps unreadable request bodies to HTTP 400 with the shared error envelope.

The lifecycle test opened the editor from the dashboard, reloaded to confirm the saved message, resolved the disruption and observed a 409 and the resolved detail in a second tab with an open draft. The write authorization test verified 401 and 403 for guests and passengers and confirmed the public read preserved the original record.

### RF-052

The local integration combines `d650118` from the staff operations branch with PR #15 at `6017a3681a7f8ad0e65e77ee9248ebce7113027a`. The branch publication is pending the merge of PR #15 into `main`.

| Check | Command in the working directory or container | Observed result |
|---|---|---|
| Dependency baseline | `mvn -o -B verify` for Ticketing after the provisional merge | 221 passed, including validation acceptance and the V3-to-latest migration. |
| Initial API tests | Targeted `listLineTrips_historicalParentsAndTrips_returnsReferencesWithEffectiveState` and `getReport_combinedFiltersAndTiedTimes_preservesBoundariesOrderAndFullTotals` in the integrated baseline | The historical lookup returned 500 and Ticketing returned 403 because the report routes were absent. |
| Final Core suite | `mvn -o -B verify org.apache.maven.plugins:maven-checkstyle-plugin:3.3.1:check` with PostgreSQL and RabbitMQ Testcontainers | 228 passed. Checkstyle reported zero violations. |
| Final Ticketing suite | `mvn -o -B verify org.apache.maven.plugins:maven-checkstyle-plugin:3.3.1:check` with PostgreSQL and RabbitMQ Testcontainers | 226 passed, including five report tests. Checkstyle reported zero violations. |
| Final frontend suite | `npm run lint -- --max-warnings=0`, `NODE_OPTIONS=--no-experimental-webstorage npm run test:unit` and `npm run build` on local Node 26 | Lint and build passed. 109 Vitest tests passed. |
| Browser checks | Chromium Playwright with `BASE_URL=http://nginx` and one worker for the report, staff access, network, timetable, catalogue and purchases | 11 passed in isolated Compose with the verified Core and Ticketing JARs and frontend build mounted read-only. |

The end-to-end report test bought a ticket, accepted a validation via the integrated PR #15 API, then retired its planned trip. The staff dashboard returned that validation after applying the line, trip and ticket type filters and showed one accepted validation and one distinct ticket.

## AI assistance and human decisions

The user confirmed that staff resolve incompatible trips before applying a route change. The specification keeps the existing trip sequence when only timing or metadata changes, including seeded inbound examples. See the [critical review](review.md) for additional findings.

## Remaining verification

The RF-052 publication requires the merged PR #15 baseline and a rerun of local validation and CI. The group-wide Compose and Playwright scenarios also require the notification changes before the PR is promoted.
