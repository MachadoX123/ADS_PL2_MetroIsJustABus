package com.metroisjustabus.ticketing.purchase;

public final class PurchaseNotFoundException extends RuntimeException {
    public PurchaseNotFoundException() {
        super("No purchase was found for this key.");
    }
}
