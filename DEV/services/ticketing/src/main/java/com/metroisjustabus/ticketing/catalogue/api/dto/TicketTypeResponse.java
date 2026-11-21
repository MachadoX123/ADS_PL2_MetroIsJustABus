package com.metroisjustabus.ticketing.catalogue.api.dto;

import com.metroisjustabus.ticketing.catalogue.TicketType;
import java.util.UUID;

/** Read-only projection of staff-configured catalogue data, with no invented fare values. */
public record TicketTypeResponse(
        UUID id,
        String code,
        String name,
        String price,
        String currency,
        Integer journeyLimit,
        String validityPolicy) {

    public static TicketTypeResponse from(TicketType ticketType) {
        return new TicketTypeResponse(ticketType.getId(), ticketType.getCode(),
                ticketType.getName(), ticketType.getPriceAmount().toPlainString(),
                ticketType.getCurrencyCode(), ticketType.getJourneyLimit(),
                ticketType.getValidityPolicy());
    }
}
