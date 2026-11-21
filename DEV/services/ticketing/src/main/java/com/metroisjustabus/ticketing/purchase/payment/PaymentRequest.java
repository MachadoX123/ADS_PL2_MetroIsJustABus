package com.metroisjustabus.ticketing.purchase.payment;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.UUID;

/** A stable operation ID, catalogued price and a diagnostic (not financial) correlation ID. */
public record PaymentRequest(UUID operationId, BigDecimal amount, String currency, String correlationId) {
    public PaymentRequest {
        Objects.requireNonNull(operationId, "operationId is required");
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
        try {
            amount = amount.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("amount must have at most two decimal places", e);
        }
        if (amount.precision() - amount.scale() > 8) {
            throw new IllegalArgumentException("amount exceeds the ticketing currency precision");
        }
        if (currency == null || !currency.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException("currency must be a three-letter uppercase ISO code");
        }
        if (correlationId != null && (correlationId.isBlank() || correlationId.length() > 128)) {
            throw new IllegalArgumentException("correlationId must be nonblank and at most 128 characters");
        }
    }
}
