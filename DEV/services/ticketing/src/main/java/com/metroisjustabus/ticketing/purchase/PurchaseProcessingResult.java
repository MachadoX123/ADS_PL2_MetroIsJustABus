package com.metroisjustabus.ticketing.purchase;

import com.metroisjustabus.ticketing.purchase.payment.PaymentOutcome;
import com.metroisjustabus.ticketing.ticket.TicketState;
import java.util.UUID;

/**
 * Internal workflow snapshot, deliberately NOT an HTTP contract (DEC-TKP-04).
 * immediatePaymentOutcome is null on a replay because no new payment was attempted.
 * A null ticketId means no ticket was issued; only COMPLETED is successful.
 */
public record PurchaseProcessingResult(
        UUID purchaseId,
        String purchaseStatus,
        UUID ticketId,
        TicketState ticketState,
        PaymentOutcome immediatePaymentOutcome,
        boolean newlyClaimed) {
    public boolean completed() {
        return PurchaseIssuanceService.COMPLETED_STATUS.equals(purchaseStatus) && ticketId != null;
    }
}
