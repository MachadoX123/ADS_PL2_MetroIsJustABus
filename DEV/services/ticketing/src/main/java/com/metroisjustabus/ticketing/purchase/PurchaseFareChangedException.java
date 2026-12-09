package com.metroisjustabus.ticketing.purchase;

public final class PurchaseFareChangedException extends RuntimeException {
    public PurchaseFareChangedException() {
        super("The fare changed. Review the current fare before confirming.");
    }
}
