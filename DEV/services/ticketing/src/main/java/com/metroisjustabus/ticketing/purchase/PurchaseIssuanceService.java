package com.metroisjustabus.ticketing.purchase;

import com.metroisjustabus.ticketing.ticket.Ticket;
import com.metroisjustabus.ticketing.ticket.TicketRepository;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * TASK-TKP-10: complete an already approved payment and issue its single ticket.
 *
 * This is a separate Spring bean so @Transactional is actually applied when
 * invoked by PurchaseWorkflowService. The DB row lock serializes concurrent
 * finalizers, and the unique tickets.purchase_id constraint is a second guard.
 * PaymentGateway is NEVER called inside this transaction.
 */
@Service
public class PurchaseIssuanceService {

    public static final String COMPLETED_STATUS = "COMPLETED";

    private final PurchaseRepository purchases;
    private final TicketRepository tickets;

    public PurchaseIssuanceService(PurchaseRepository purchases, TicketRepository tickets) {
        this.purchases = purchases;
        this.tickets = tickets;
    }

    /** Only an internally confirmed PaymentGateway.APPROVED result may invoke this method. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public IssuedTicketResult finalizeApproved(UUID purchaseId, UUID paymentOperationId,
                                                String paymentReference) {
        Objects.requireNonNull(purchaseId, "purchaseId is required");
        Objects.requireNonNull(paymentOperationId, "paymentOperationId is required");
        if (paymentReference == null || paymentReference.isBlank()) {
            throw new IllegalArgumentException("A confirmed payment reference is required");
        }

        Purchase purchase = purchases.findByIdForUpdate(purchaseId)
                .orElseThrow(() -> new IllegalArgumentException("Purchase not found"));
        if (!paymentOperationId.equals(purchase.getPaymentOperationId())) {
            throw new IllegalArgumentException("Payment operation does not match this purchase");
        }

        // A replay cannot issue another ticket or modify an already finalized purchase.
        if (COMPLETED_STATUS.equals(purchase.getStatus())) {
            Ticket existing = tickets.findByPurchase_Id(purchaseId)
                    .orElseThrow(() -> new IllegalStateException("Completed purchase has no issued ticket"));
            return result(purchaseId, existing);
        }
        if (!PurchaseOperationService.INITIAL_STATUS.equals(purchase.getStatus())
                && !PurchaseRecoveryService.PAYMENT_APPROVED.equals(purchase.getStatus())
                && !PurchaseRecoveryService.PAYMENT_UNKNOWN.equals(purchase.getStatus())) {
            throw new IllegalStateException("Purchase cannot be finalized from its current status");
        }
        if (tickets.findByPurchase_Id(purchaseId).isPresent()) {
            throw new IllegalStateException("Pending purchase unexpectedly already has a ticket");
        }

        // Derive identity and ticket type from the persisted purchase, never caller input.
        // The configured quota is not consumed, and pass activation is not started.
        Ticket issued = new Ticket(purchase, purchase.getTicketType(),
                purchase.getPassengerId(), purchase.getTicketType().getJourneyLimit());
        purchase.recordStatus(COMPLETED_STATUS, paymentReference, null);
        tickets.saveAndFlush(issued);
        purchases.saveAndFlush(purchase);
        // Both writes commit together, or both roll back if either fails.
        return result(purchaseId, issued);
    }

    private static IssuedTicketResult result(UUID purchaseId, Ticket ticket) {
        return new IssuedTicketResult(purchaseId, ticket.getId(), ticket.getState());
    }
}
