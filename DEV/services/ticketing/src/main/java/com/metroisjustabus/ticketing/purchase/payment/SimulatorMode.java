package com.metroisjustabus.ticketing.purchase.payment;

/** Controlled fault injection, configured on the server and never from an HTTP request. */
public enum SimulatorMode {
    APPROVE,
    REJECT,
    TIMEOUT_BEFORE_PROCESSING,
    TIMEOUT_AFTER_APPROVAL
}
