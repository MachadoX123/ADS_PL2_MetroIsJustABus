package com.metroisjustabus.ticketing.purchase;

import com.metroisjustabus.ticketing.ticket.TicketState;
import java.util.UUID;

/** Ticketing-local, committed issuance result; not an HTTP response contract. */
public record IssuedTicketResult(UUID purchaseId, UUID ticketId, TicketState ticketState) { }
