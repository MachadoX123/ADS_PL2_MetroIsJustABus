package com.metroisjustabus.ticketing.ticket.api.dto;

import com.metroisjustabus.ticketing.ticket.Ticket;
import java.time.Instant;
import java.util.UUID;

/** Passenger ticket projection; never serializes owner UUID, JPA or payment details. */
public record TicketSummaryResponse(
        UUID ticketId,
        UUID ticketTypeId,
        String ticketTypeName,
        String state,
        Integer remainingJourneys,
        Instant firstValidatedAt,
        Instant expiresAt) {

    public static TicketSummaryResponse from(Ticket ticket, Instant now) {
        return new TicketSummaryResponse(ticket.getId(), ticket.getTicketType().getId(),
                ticket.getTicketTypeNameSnapshot(), ticket.effectiveState(now).name(),
                ticket.getRemainingJourneys(), ticket.getFirstValidatedAt(), ticket.effectiveExpiry());
    }
}
