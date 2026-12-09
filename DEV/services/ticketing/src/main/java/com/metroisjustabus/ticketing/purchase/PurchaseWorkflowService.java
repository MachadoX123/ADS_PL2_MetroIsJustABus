package com.metroisjustabus.ticketing.purchase;

import com.metroisjustabus.ticketing.purchase.payment.PaymentGateway;
import com.metroisjustabus.ticketing.purchase.payment.PaymentOutcome;
import com.metroisjustabus.ticketing.purchase.payment.PaymentRequest;
import com.metroisjustabus.ticketing.purchase.payment.PaymentResult;
import com.metroisjustabus.ticketing.ticket.Ticket;
import com.metroisjustabus.ticketing.ticket.TicketRepository;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * TASK-TKP-10: orchestrate the single-ticket purchase without opening a
 * database transaction across an external/simulated payment call.
 *
 * Only the winner of TASK-TKP-09's durable atomic claim can authorize.
 * Duplicate HTTP attempts must NEVER trigger another authorization.
 * TASK-TKP-12 persists failure states and invokes technical compensation on
 * approved-but-not-issued operations; unverified payment never means success.
 */
@Service
public class PurchaseWorkflowService {
    private static final Logger log = LoggerFactory.getLogger(PurchaseWorkflowService.class);

    private final PurchaseOperationService operations;
    private final PurchaseIssuanceService issuance;
    private final PurchaseRepository purchases;
    private final TicketRepository tickets;
    private final PaymentGateway paymentGateway;
    private final PurchaseRecoveryService recovery;

    public PurchaseWorkflowService(PurchaseOperationService operations,
                                   PurchaseIssuanceService issuance,
                                   PurchaseRepository purchases,
                                   TicketRepository tickets,
                                   PaymentGateway paymentGateway,
                                   PurchaseRecoveryService recovery) {
        this.operations = operations;
        this.issuance = issuance;
        this.purchases = purchases;
        this.tickets = tickets;
        this.paymentGateway = paymentGateway;
        this.recovery = recovery;
    }

    /** Passenger UUID must come from the verified Core principal (TASK-TKP-11). */
    public PurchaseProcessingResult purchase(UUID verifiedPassengerId, UUID ticketTypeId,
                                             String idempotencyKey) {
        return purchase(verifiedPassengerId, ticketTypeId, idempotencyKey, null);
    }

    public PurchaseProcessingResult replay(UUID verifiedPassengerId, UUID ticketTypeId, String idempotencyKey) {
        PurchaseClaimResult claim = operations.replay(verifiedPassengerId, ticketTypeId, idempotencyKey);
        return readExisting(claim.purchaseId(), verifiedPassengerId);
    }

    public PurchaseProcessingResult purchase(UUID verifiedPassengerId, UUID ticketTypeId, String idempotencyKey,
                                             PurchaseFare expectedFare) {
        PurchaseClaimResult claim = operations.claim(verifiedPassengerId, ticketTypeId, idempotencyKey, expectedFare);
        if (!claim.mayInitiatePayment()) {
            return readExisting(claim.purchaseId(), verifiedPassengerId);
        }

        // All gateway I/O is outside a DB transaction. Only the claim winner authorizes.
        PaymentResult payment;
        try {
            payment = Objects.requireNonNull(paymentGateway.authorize(
                    new PaymentRequest(claim.paymentOperationId(), claim.amountSnapshot(),
                            claim.currencySnapshot(), claim.purchaseId().toString())),
                    "Payment gateway must return an explicit outcome");
        } catch (RuntimeException gatewayFailure) {
            recovery.recordUnknown(claim.purchaseId(), "PAYMENT_COMMUNICATION_FAILED");
            throw gatewayFailure; // Existing HTTP 500 contract remains unchanged.
        }
        if (payment.outcome() == PaymentOutcome.REJECTED) {
            recovery.recordRejected(claim.purchaseId());
            return new PurchaseProcessingResult(claim.purchaseId(), PurchaseRecoveryService.REJECTED,
                    null, null, PaymentOutcome.REJECTED, true);
        }
        if (payment.outcome() == PaymentOutcome.UNKNOWN) {
            recovery.recordUnknown(claim.purchaseId(), "PAYMENT_OUTCOME_UNKNOWN");
            return new PurchaseProcessingResult(claim.purchaseId(), PurchaseRecoveryService.PAYMENT_UNKNOWN,
                    null, null, PaymentOutcome.UNKNOWN, true);
        }

        // Proven approval: persist its reference before issuing, so a crash can
        // be reconciled. If issuance fails, attempt technical compensation.
        try {
            recovery.recordApproved(claim.purchaseId(), payment.reference());
            IssuedTicketResult ticket = issuance.finalizeApproved(
                    claim.purchaseId(), claim.paymentOperationId(), payment.reference());
            return new PurchaseProcessingResult(ticket.purchaseId(),
                    PurchaseIssuanceService.COMPLETED_STATUS, ticket.ticketId(),
                    ticket.ticketState(), payment.outcome(), true);
        } catch (RuntimeException issuanceFailure) {
            try {
                recovery.compensateConfirmedApproval(claim.purchaseId());
            } catch (RuntimeException recoveryFailure) {
                // DB outages may prevent even recording the compensation intent.
                // Keep the original failure; expose neither success nor secrets.
                log.error("Purchase {} compensation could not be durably recorded; operator action required",
                        claim.purchaseId());
                issuanceFailure.addSuppressed(recoveryFailure);
            }
            throw issuanceFailure; // Never report a failed issuance as a sale.
        }
    }

    private PurchaseProcessingResult readExisting(UUID purchaseId, UUID passengerId) {
        Purchase purchase = purchases.findByIdAndPassengerId(purchaseId, passengerId)
                .orElseThrow(() -> new IllegalStateException("Claimed purchase was not found"));
        if (PurchaseIssuanceService.COMPLETED_STATUS.equals(purchase.getStatus())) {
            Ticket ticket = tickets.findByPurchase_Id(purchaseId)
                    .orElseThrow(() -> new IllegalStateException("Completed purchase has no issued ticket"));
            return new PurchaseProcessingResult(purchaseId, purchase.getStatus(),
                    ticket.getId(), ticket.getState(), null, false);
        }
        // A pending replay must not trigger another authorization, even if
        // the original request has not yet returned or its outcome is unknown.
        return new PurchaseProcessingResult(purchaseId, purchase.getStatus(),
                null, null, null, false);
    }
}
