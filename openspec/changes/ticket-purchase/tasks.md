# Implementation and Validation Tasks: Ticket Purchase and Issuance

Checked items record work already delivered in PR #9 or behavior verified in the `ff60663` snapshot. Historical runs are recorded in [the Ticket Purchase validation log](../../../.ai/sdd/specs/ticket-purchase/validation.md). This change adds the OpenSpec artifacts to that implementation.

## 1. Catalogue and Passenger Access

- [x] 1.1 Record the four catalogue types, their prices, their conditions and availability filtering (1 h).
  - **Type:** Backend / database | **Repository:** `DEV/services/ticketing` | **Area:** Catalogue and Flyway V3 | **Traceability:** RF-018, AS-06 | **Dependencies:** Existing Ticketing database.
  - **Completion:** `TicketCatalogueIntegrationTest.catalogue_FourConfiguredTypes_ReturnsOrderedPricesAndConditions` and `catalogue_UnavailableType_ExcludesItFromResults` verify both catalogue scenarios. `TicketCatalogueSeedMigrationTest` verifies the four seeded types and preservation of configured entries.
- [x] 1.2 Record the passenger-only purchase route and server-verified identity (1 h).
  - **Type:** Backend / security | **Repository:** `DEV/services/ticketing` | **Area:** Purchase HTTP and Core identity | **Traceability:** RF-020, RNF-009 | **Dependencies:** 1.1 and Core login.
  - **Completion:** `TicketPurchaseEndpointIntegrationTest` covers `anonymousPost_Returns401BeforeGatewayOrWrites`, `staffPost_Returns403BeforeGatewayOrWrites`, `unavailableTicketType_Returns404AndMakesNoPayment` and denial when Core identity is unavailable.

## 2. Checkout, Issuance and Recovery

- [x] 2.1 Record simulated payment and issuance outcomes (1 h).
  - **Type:** Backend / integration | **Repository:** `DEV/services/ticketing` | **Area:** Payment simulator and issuance | **Traceability:** RF-021, RF-023, RF-025, RF-026, AS-05 | **Dependencies:** 1.2.
  - **Completion:** `TicketPurchaseEndpointIntegrationTest` covers approved, declined and pending responses. `PurchaseIssuanceIntegrationTest` covers `purchase_TenJourneyType_PreservesFullConfiguredQuota` and `purchase_DailyPass_DoesNotStartValidityOnIssuance`. `PassengerTicketsIntegrationTest.newTimePass_LeavesActivationExpiryAndJourneyCountNull` checks the resulting pass projection.
- [x] 2.2 Record idempotency, exact replay and concurrent claims (1 h).
  - **Type:** Backend / integration | **Repository:** `DEV/services/ticketing` | **Area:** Purchase claims and persistence | **Traceability:** RF-022, RNF-007, AS-18 | **Dependencies:** 2.1.
  - **Completion:** `TicketPurchaseEndpointIntegrationTest` covers completed replay, a changed type, a missing key and a pending replay with no second payment. `PurchaseOperationClaimIntegrationTest.concurrentExactRetries_OnlyOneClaimWinsAndAllSharePaymentIdentity` checks concurrent claims.
- [x] 2.3 Record compensation and lookup-based recovery (1.5 h).
  - **Type:** Backend / integration | **Repository:** `DEV/services/ticketing` | **Area:** Recovery and Flyway V2 | **Traceability:** RF-023, RNF-006, RNF-008, AS-18 | **Dependencies:** 2.1, 2.2.
  - **Completion:** `PurchaseRecoveryIntegrationTest` checks confirmed reversal, pending compensation and recovery without another authorization. `PaymentAfterApprovalRecoveryIntegrationTest.simulator_TimeoutAfterApproval_ReconciliationCreatesExactlyOneTicket` and `PaymentBeforeProcessingRecoveryIntegrationTest.simulator_TimeoutBeforeProcessing_RemainsUncertainWithoutIssuance` cover both simulator timeout modes. Cross-restart recovery of uncertain simulator operations is deferred.

## 3. My Tickets and Integration

- [x] 3.1 Record the ownership-scoped ticket list and effective expiry (1 h).
  - **Type:** Backend / integration | **Repository:** `DEV/services/ticketing` | **Area:** Passenger tickets | **Traceability:** RF-024, RF-025, RF-026, RNF-010 | **Dependencies:** 1.2, 2.1.
  - **Completion:** `PassengerTicketsIntegrationTest` checks `twoPassengers_EachSeesOnlyOwnedTickets`, protection from spoofed owner inputs, and `elapsedJourneyWithoutStoredExpiry_ProjectsExpiryWithoutChangingDatabase`.
- [x] 3.2 Record the web flow and its failure-isolation coverage (1.5 h).
  - **Type:** Frontend / system validation | **Repository:** `DEV/frontend` | **Area:** Catalogue, checkout, My Tickets and Playwright | **Traceability:** RF-018, RF-020, RF-022, RF-024, RNF-004 | **Dependencies:** 1.1, 2.2, 3.1.
  - **Completion:** `ticketingPages.test.tsx` checks visible prices, pending checkout and rendering of a passenger's ticket. `e2e/ticket-purchase.spec.ts` covers purchase and reread after new login, authorization, retries and ownership. Its opt-in Notifications-outage case verifies purchase and retrieval with Notifications stopped.

## 4. OpenSpec Documentation

- [x] 4.1 Prepare and validate the retrospective specification (1.5 h).
  - **Type:** Documentation | **Repository:** `openspec/changes/ticket-purchase` | **Area:** Proposal, design, delta spec and task evidence | **Traceability:** RF-018, RF-020–RF-026 (issuance/read scope), RNF-004 | **Dependencies:** 1.1–3.2.
  - **Completion:** `openspec validate ticket-purchase --strict` passes. The [feature interaction log](../../../.ai/sdd/specs/ticket-purchase/ai-interaction-log.md) records the documentation work.

## Workflow Follow-up

- Review the documentation in its pull request. After merge, archive `ticket-purchase` through the OpenSpec workflow in [the project guide](../../../PROC/openspec.md). Include the archive outcome, implemented and deferred items, and the feature interaction log reference.
