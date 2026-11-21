package com.metroisjustabus.ticketing.purchase;

/** The same passenger reused an Idempotency-Key for a different request body. */
public final class IdempotencyPayloadMismatchException extends RuntimeException {
    public IdempotencyPayloadMismatchException() {
        super("Idempotency-Key was already used with a different purchase request");
    }
}
