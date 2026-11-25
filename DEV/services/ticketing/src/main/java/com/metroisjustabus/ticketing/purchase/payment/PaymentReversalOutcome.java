package com.metroisjustabus.ticketing.purchase.payment;

/** Reversal results are idempotent and do not imply a customer refund feature. */
public enum PaymentReversalOutcome { REVERSED, ALREADY_REVERSED, NOT_REVERSIBLE, NOT_FOUND }
