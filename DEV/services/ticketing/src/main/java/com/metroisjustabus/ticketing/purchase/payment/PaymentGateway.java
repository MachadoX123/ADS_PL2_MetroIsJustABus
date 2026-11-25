package com.metroisjustabus.ticketing.purchase.payment;

import java.util.UUID;

/** Boundary for payment simulation; purchase orchestration depends only on this port. */
public interface PaymentGateway {
    /** A repeated operation ID MUST NOT create a second payment effect. */
    PaymentResult authorize(PaymentRequest request);

    /** Query a potentially ambiguous outcome without authorizing again. */
    PaymentStatus lookup(UUID operationId);

    /** Technical compensation; distinct from customer-initiated refunds. */
    PaymentReversalOutcome reverse(UUID operationId);
}
