package com.metroisjustabus.ticketing.purchase;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Durable purchase identity/snapshot returned by the short database claim.
 * Only a newly created claim may initiate the FIRST payment authorization.
 * An existing claim must instead be observed/reconciled, never reauthorized.
 */
public record PurchaseClaimResult(
        UUID purchaseId,
        UUID passengerId,
        UUID ticketTypeId,
        UUID paymentOperationId,
        String requestFingerprint,
        String status,
        BigDecimal amountSnapshot,
        String currencySnapshot,
        boolean newlyClaimed
) {
    public boolean mayInitiatePayment() {
        return newlyClaimed;
    }
}
