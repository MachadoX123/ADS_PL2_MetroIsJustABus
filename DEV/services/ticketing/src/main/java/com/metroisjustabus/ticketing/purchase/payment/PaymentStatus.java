package com.metroisjustabus.ticketing.purchase.payment;

import java.util.Objects;

/** Reconciliation view; an unknown state cannot authorize ticket issuance. */
public record PaymentStatus(PaymentState state, String reference) {
    public PaymentStatus {
        Objects.requireNonNull(state, "state is required");
    }
    public static PaymentStatus missing() {
        return new PaymentStatus(PaymentState.NOT_FOUND, null);
    }
}
