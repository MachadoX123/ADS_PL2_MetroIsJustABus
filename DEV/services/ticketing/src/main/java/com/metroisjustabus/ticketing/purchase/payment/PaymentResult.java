package com.metroisjustabus.ticketing.purchase.payment;

import java.util.Objects;

/** Immediate response. UNKNOWN requires lookup/reconciliation before ticket issuance. */
public record PaymentResult(PaymentOutcome outcome, String reference) {
    public PaymentResult {
        Objects.requireNonNull(outcome, "outcome is required");
        if (outcome == PaymentOutcome.APPROVED && (reference == null || reference.isBlank())) {
            throw new IllegalArgumentException("approved payment requires a reference");
        }
        if (outcome != PaymentOutcome.APPROVED && reference != null) {
            throw new IllegalArgumentException("only an approved result may expose a reference");
        }
    }
    public static PaymentResult approved(String reference) {
        return new PaymentResult(PaymentOutcome.APPROVED, reference);
    }
    public static PaymentResult rejected() {
        return new PaymentResult(PaymentOutcome.REJECTED, null);
    }
    public static PaymentResult unknown() {
        return new PaymentResult(PaymentOutcome.UNKNOWN, null);
    }
}
