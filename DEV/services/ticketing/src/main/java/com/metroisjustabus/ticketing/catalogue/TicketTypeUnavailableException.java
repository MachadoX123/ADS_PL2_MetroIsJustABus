package com.metroisjustabus.ticketing.catalogue;

/** Domain outcome when a newly requested ticket category cannot be purchased. */
public final class TicketTypeUnavailableException extends RuntimeException {
    public TicketTypeUnavailableException() {
        super("Ticket type is not available");
    }
}
