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
| RF-050, CAT-S02 | OPS-10 | `ticketingPages.test.tsx` | `checkout_replayedPurchaseAfterFareChange_showsRecordedPurchaseAmount` | Pass |
| RF-050, CAT-S01 and CAT-S03 | OPS-10 | `staff-ticket-catalogue.spec.ts` | `catalogue_staffEditsFromDashboard_publicCatalogueReflectsChanges` | Pass |
| RF-050, CAT-S04 | OPS-20 | `StaffTicketCatalogueIntegrationTest` | `checkout_requestLostBeforeClaim_requiresCurrentFareBeforeCharging`, `checkout_invalidModeOrFare_rejectsBeforeCreatingPurchase` | Pass |
| RF-050, CAT-S02 | OPS-20 | `StaffTicketCatalogueIntegrationTest` | `checkout_catalogueChangesAfterClaim_usesRecordedFare` | Pass |
| RF-050, CAT-S04 | OPS-20 | `ticketingPages.test.tsx` | `checkout_requestLostBeforeClaim_requiresConfirmationAtCurrentFare`, `checkout_fareChangedBeforeClaim_requiresConfirmationAgain` | Pass |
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
| RF-053, PROP-S01, PROP-S02 | OPS-16, OPS-18 | `staff-propagation.spec.ts` | `staffChanges_affectedPassengersSeeUpdatedTimetableAndInbox` | Pass |
| RF-053, PROP-S02 | OPS-17 | `StaffTimetableIntegrationTest` | `updateSchedule_publishedDayChange_recordsBothDaysAndSkipsNoOps` | Pass |
| RF-053, PROP-S03 | OPS-17 | `StaffTimetableIntegrationTest` | `updateSchedule_rolledBackTransaction_preservesPublicDataAndOutbox` | Pass |
| RF-053, PROP-S02, PROP-S03 | OPS-17 | `StaffTimetableIntegrationTest` | `updateSchedule_legacyPathValidatesParentAndUsesTheSameEvent` | Pass |
| RF-053, PROP-S02 | OPS-17 | `ScheduleServiceTest` | `updateSchedule_legacyRequest_delegatesToStaffTimetable` | Pass |
| RF-053, PROP-S03 | OPS-17 | `ScheduleServiceTest` | `updateSchedule_scheduleNotFound_skipsResponseLookup` | Pass |
| RF-053, PROP-S02 | OPS-17 | `StaffTimetableIntegrationTest` | `updateTrip_draftActivationAndRetirement_emitsOnlyEffectiveChanges` | Pass |
| RF-053, PROP-S02, PROP-S03 | OPS-17 | `StaffTimetableIntegrationTest` | `updateDisruption_retargetAndRepeatedResolution_recordsEachEffectiveChange` | Pass |
| RF-053, PROP-S03 | OPS-18 | `OutboxRelayIntegrationTest` | `publishPendingEvents_unroutableThenRouted_confirmsCommittedEventWithStableHeaders` | Pass |
| RF-053, PROP-S02, PROP-S03 | OPS-18 | `NotificationFlowIntegrationTest` | `processEvent_retargetedDisruption_filtersOccurrenceDatesAndDeduplicatesEligiblePassengers` | Pass |
| RF-053, PROP-S02, PROP-S03 | OPS-18 | `NotificationFlowIntegrationTest` | `processEvent_subscriptionCreatedAfterQueuedChange_skipsHistoricalNotification` | Pass |
| RF-053, PROP-S04 | OPS-21 | `StaffTimetableIntegrationTest` | `createDisruption_overnightTrips_usesDeparturesWithOverlappingTimes`, `createDisruption_openEndedWindow_preservesFirstOverlappingServiceDate` | Pass |
| RF-053, PROP-S04 | OPS-21 | `NotificationFlowIntegrationTest` | `processEvent_overnightDisruption_notifiesOnlyOverlappingOccurrenceAndRecurringTrips` | Pass |
| RF-049, RF-053 | OPS-19 | `TripOccupancyIntegrationTest` | `migration_freshPostgres_appliesV19AndValidatesHistory` | Pass |
| RF-048, RF-049, RF-053 | OPS-19 | `TripOccupancyIntegrationTest` | `migration_upgradeFromMainV17_preservesOperationalData` | Pass |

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

### RF-053

The local integration starts from RF-052 at `41484a6` and includes Notifications PR #22 at `6e30acc1f72127afd6b1ed16326ad3a5b9a95ec0`. Core keeps the dependency outbox migration at V17 and applies the staff migrations at V18 and V19.

| Check | Command in the working directory or container | Observed result |
|---|---|---|
| Initial acceptance tests | Targeted tests for the published weekday change and legacy schedule PATCH on the integration baseline | A published edit had no outbox event. The legacy PATCH to the wrong line returned 404 after writing the change. |
| Core | `mvn -o -B verify` in Maven 3.9 / Java 21 with PostgreSQL and RabbitMQ Testcontainers | 236 passed. Fresh and historical schemas validated. Confirmed migration from V17 to V18 and V18 to V19 with route and occurrence data preserved. |
| Ticketing | `mvn -o -B verify` in the same Java environment | 226 passed, including validation, reporting and purchase regressions. |
| Notifications | `mvn -o -B verify` in the same Java environment | 41 passed, including version 1 compatibility, effective targets and service dates, delivery preferences, replay and subscriptions created after the event. |
| Frontend | `NODE_OPTIONS=--no-experimental-webstorage npm run test:unit`, `npm run lint -- --max-warnings=0` and `npm run build` | 119 Vitest tests passed. Lint and build passed. |
| Static analysis | Checkstyle 3.3.1 with the project's Core Google configuration, and PMD 3.21.2 on clean source copies | No Checkstyle errors using the Google configuration. PMD reported existing findings. Notifications runs the default Checkstyle configuration in CI and had existing non-blocking findings under that configuration. |
| Browser regression | Playwright in isolated Compose using the tested Core, Ticketing and Notifications JARs and frontend build | 39 passed in the standard run. The browser observed the updated time after focus and the eligible passenger's in-app notifications. The opt-in purchase test passed separately with Notifications stopped. |
| Recovery and replay | Stop only Notifications in the isolated stack, change the timetable, read the public schedule, restart Notifications and replay the recorded RabbitMQ event ID | The staff write and public read succeeded during the outage. After restart the eligible passenger had one in-app delivery and one email in Mailpit. The replay produced no extra delivery. |

### Integration for PR #21

The release candidate integrates `main` at `fa1f457`, including PRs #15 and #22. Flyway applies the staff active flags as V18 and V19 after the V17 outbox. The upgrade exercises an existing route, trip, dated occurrence, occupancy validation and outbox row.

| Check | Result |
|---|---|
| Core, Ticketing and Notifications | 242 Core, 237 Ticketing and 44 Notifications tests passed with Maven and Java 21. |
| Frontend | 119 Vitest tests passed. ESLint and the production build passed. |
| Static analysis | Checkstyle reported zero violations with the Core rules. The default PMD checks report existing findings on the clean source copies. |
| Browser | 45 Playwright tests passed in isolated Compose, including the separately enabled capacity and Notifications outage purchase scenarios. |
| Ticket validation and occupancy | TVL-10 passed in the same Compose project. Wrong dates and out-of-window requests were rejected, the outbox recovered after a RabbitMQ outage, and duplicate delivery preserved the occupancy total. |
| Notifications | Staff saved and passengers read a schedule while Notifications was stopped. After restart the inbox showed one item and Mailpit received one email. Replaying the same event preserved both counts. |
| OpenSpec | Strict validation for `staff-operations` passed. |

The initial retirement test reproduced HTTP 200 on the merged Core resolver after a trip was deactivated. The resolver then rejected the retired trip with `TRIP_NOT_SCHEDULED` and returned the same stored occupancy through the historical read path.

## AI assistance and human decisions

The user confirmed that staff resolve incompatible trips before applying a route change. The specification keeps the existing trip sequence when only timing or metadata changes, including seeded inbound examples. For RF-053 the user approved an isolated worktree with both dependencies and the compatible outbox and consumer changes. See the [critical review](review.md) for additional findings.

## Release verification

The GitHub checks and review for the published release candidate are tracked in PR #21.

### Checkout review fixes (2026-12-08)

The new checkout regressions failed on the previous implementation. After the fix, Ticketing passed 240 tests under `mvn -o -B verify` with Java 21, PostgreSQL and RabbitMQ Testcontainers. Frontend lint, all 121 Vitest tests, the production build, Checkstyle and strict OpenSpec validation passed.

### Overnight disruption follow-up (2026-12-08)

Both new Core scenarios failed against the previous service-date bounds. After the fix, 244 Core tests and 45 Notifications tests passed under `mvn -o -B verify`. Core Checkstyle found zero violations, and strict OpenSpec validation passed.
