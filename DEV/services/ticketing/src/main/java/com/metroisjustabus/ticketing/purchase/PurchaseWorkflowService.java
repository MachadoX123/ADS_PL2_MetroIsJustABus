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

/**
 * TASK-TKP-10: orchestrate the single-ticket purchase without opening a
 * database transaction across an external/simulated payment call.
 *
 * Only the winner of TASK-TKP-09's durable atomic claim can authorize.
 * Duplicate HTTP attempts must NEVER trigger another authorization. Recovery
 * of rejected/unknown payments and paid-but-not-issued operations belongs to
 * TASK-TKP-12; this service does not falsely mark them as COMPLETED.
 */
@Service
public class PurchaseWorkflowService {

    private final PurchaseOperationService operations;
    private final PurchaseIssuanceService issuance;
    private final PurchaseRepository purchases;
    private final TicketRepository tickets;
    private final PaymentGateway paymentGateway;

    public PurchaseWorkflowService(PurchaseOperationService operations,
                                   PurchaseIssuanceService issuance,
                                   PurchaseRepository purchases,
                                   TicketRepository tickets,
                                   PaymentGateway paymentGateway) {
        this.operations = operations;
        this.issuance = issuance;
        this.purchases = purchases;
        this.tickets = tickets;
        this.paymentGateway = paymentGateway;
    }

    /** Passenger UUID must come from the verified Core principal (TASK-TKP-11). */
    public PurchaseProcessingResult purchase(UUID verifiedPassengerId, UUID ticketTypeId,
                                             String idempotencyKey) {
        PurchaseClaimResult claim = operations.claim(verifiedPassengerId, ticketTypeId, idempotencyKey);
        if (!claim.mayInitiatePayment()) {
            return readExisting(claim.purchaseId(), verifiedPassengerId);
        }

        // The claim transaction already committed; no DB row lock is held here.
        PaymentResult payment = Objects.requireNonNull(paymentGateway.authorize(
                new PaymentRequest(claim.paymentOperationId(), claim.amountSnapshot(),
                        claim.currencySnapshot(), claim.purchaseId().toString())),
                "Payment gateway must return an explicit outcome");
        if (payment.outcome() == PaymentOutcome.APPROVED) {
            IssuedTicketResult ticket = issuance.finalizeApproved(
                    claim.purchaseId(), claim.paymentOperationId(), payment.reference());
            return new PurchaseProcessingResult(ticket.purchaseId(),
                    PurchaseIssuanceService.COMPLETED_STATUS, ticket.ticketId(),
                    ticket.ticketState(), payment.outcome(), true);
        }

        // Neither rejection nor an ambiguous timeout authorizes issuance.
        // Failure-state persistence and reconciliation are TASK-TKP-12.
        return new PurchaseProcessingResult(claim.purchaseId(),
                PurchaseOperationService.INITIAL_STATUS, null, null, payment.outcome(), true);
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
