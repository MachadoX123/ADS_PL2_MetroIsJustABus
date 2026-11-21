package com.metroisjustabus.ticketing.purchase.payment;

/** An ambiguous outcome is NEVER interpreted as a confirmed rejection or success. */
public enum PaymentOutcome { APPROVED, REJECTED, UNKNOWN }
