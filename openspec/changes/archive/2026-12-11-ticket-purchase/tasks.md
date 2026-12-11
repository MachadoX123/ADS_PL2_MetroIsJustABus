# Implementation & Validation Tasks: Ticket Purchase & Issuance (RF-018, RF-020 to RF-026)

## 1. Catalogue & Passenger Access (RF-018, RF-020)

- [x] 1.1 Four-type catalogue, configured fares and availability filtering
  - **Type:** Backend / database | **Repository:** `DEV/services/ticketing` | **Area:** Catalogue and Flyway V3 | **Traceability:** RF-018, AS-06 | **Dependencies:** Existing Ticketing database.
  - **Completion:** `TicketCatalogueIntegrationTest.catalogue_FourConfiguredTypes_ReturnsOrderedPricesAndConditions` and `catalogue_UnavailableType_ExcludesItFromResults` verify both catalogue scenarios. `TicketCatalogueSeedMigrationTest` verifies the four seeded types and preservation of configured entries.

- [x] 1.2 Passenger-only purchase endpoint and server-side identity verification
  - **Type:** Backend / security | **Repository:** `DEV/services/ticketing` | **Area:** Purchase HTTP and Core identity | **Traceability:** RF-020, RNF-009 | **Dependencies:** 1.1 and Core login.
  - **Completion:** `TicketPurchaseEndpointIntegrationTest` covers `anonymousPost_Returns401BeforeGatewayOrWrites`, `staffPost_Returns403BeforeGatewayOrWrites`, `unavailableTicketType_Returns404AndMakesNoPayment` and denial when Core identity is unavailable.

## 2. Checkout, Issuance & Recovery (RF-021, RF-022, RF-023, RF-025, RF-026)

- [x] 2.1 Simulated payment outcomes and initial ticket issuance
  - **Type:** Backend / integration | **Repository:** `DEV/services/ticketing` | **Area:** Payment simulator and issuance | **Traceability:** RF-021, RF-023, RF-025, RF-026, AS-05 | **Dependencies:** 1.2.
  - **Completion:** `TicketPurchaseEndpointIntegrationTest` covers approved, declined and pending responses. `PurchaseIssuanceIntegrationTest` covers `purchase_TenJourneyType_PreservesFullConfiguredQuota` and `purchase_DailyPass_DoesNotStartValidityOnIssuance`. `PassengerTicketsIntegrationTest.newTimePass_LeavesActivationExpiryAndJourneyCountNull` checks the resulting pass projection.

- [x] 2.2 Purchase idempotency, exact replay and concurrent claims
  - **Type:** Backend / integration | **Repository:** `DEV/services/ticketing` | **Area:** Purchase claims and persistence | **Traceability:** RF-022, RNF-007, AS-18 | **Dependencies:** 2.1.
  - **Completion:** `TicketPurchaseEndpointIntegrationTest` covers completed replay, a changed type, a missing key and a pending replay with no second payment. `PurchaseOperationClaimIntegrationTest.concurrentExactRetries_OnlyOneClaimWinsAndAllSharePaymentIdentity` checks concurrent claims.

- [x] 2.3 Payment compensation and reconciliation of uncertain outcomes
  - **Type:** Backend / integration | **Repository:** `DEV/services/ticketing` | **Area:** Recovery and Flyway V2 | **Traceability:** RF-023, RNF-006, RNF-008, AS-18 | **Dependencies:** 2.1, 2.2.
  - **Completion:** `PurchaseRecoveryIntegrationTest` checks confirmed reversal, pending compensation and recovery without another authorization. `PaymentAfterApprovalRecoveryIntegrationTest.simulator_TimeoutAfterApproval_ReconciliationCreatesExactlyOneTicket` and `PaymentBeforeProcessingRecoveryIntegrationTest.simulator_TimeoutBeforeProcessing_RemainsUncertainWithoutIssuance` cover both simulator timeout modes. Cross-restart recovery of uncertain simulator operations is deferred.

## 3. My Tickets & Integration (RF-024, RNF-004)

- [x] 3.1 Ownership-scoped My Tickets list and effective expiry
  - **Type:** Backend / integration | **Repository:** `DEV/services/ticketing` | **Area:** Passenger tickets | **Traceability:** RF-024, RF-025, RF-026, RNF-010 | **Dependencies:** 1.2, 2.1.
  - **Completion:** `PassengerTicketsIntegrationTest` checks `twoPassengers_EachSeesOnlyOwnedTickets`, protection from spoofed owner inputs, and `elapsedJourneyWithoutStoredExpiry_ProjectsExpiryWithoutChangingDatabase`.

- [x] 3.2 Ticket Purchase pages and full-stack failure-isolation coverage
  - **Type:** Frontend / system validation | **Repository:** `DEV/frontend` | **Area:** Catalogue, checkout, My Tickets and Playwright | **Traceability:** RF-018, RF-020, RF-022, RF-024, RNF-004 | **Dependencies:** 1.1, 2.2, 3.1.
  - **Completion:** `ticketingPages.test.tsx` checks visible prices, pending checkout and rendering of a passenger's ticket. `e2e/ticket-purchase.spec.ts` covers purchase and reread after new login, authorization, retries and ownership. Its opt-in Notifications-outage case verifies purchase and retrieval with Notifications stopped.

## 4. Documentation & Requirements Traceability

- [x] 4.1 OpenSpec documentation of the merged Ticket Purchase implementation
  - **Type:** Documentation | **Repository:** `openspec/changes/ticket-purchase` | **Area:** Proposal, design, delta spec and task evidence | **Traceability:** RF-018, RF-020–RF-026 (issuance/read scope), RNF-004 | **Dependencies:** 1.1–3.2.
  - **Completion:** `openspec validate ticket-purchase --strict` passes. The [Ticket Purchase validation log](../../../.ai/sdd/specs/ticket-purchase/validation.md) records the historical implementation and test evidence for PR #9. The [feature interaction log](../../../.ai/sdd/specs/ticket-purchase/ai-interaction-log.md) records the documentation work.
