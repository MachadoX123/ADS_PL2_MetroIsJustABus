package com.metroisjustabus.ticketing.purchase.payment;

/** Queried simulator-side state; separate from Purchase.status and TicketState. */
public enum PaymentState { APPROVED, REJECTED, UNKNOWN, REVERSED, NOT_FOUND }
