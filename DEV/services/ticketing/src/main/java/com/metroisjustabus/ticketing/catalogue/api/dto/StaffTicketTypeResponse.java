package com.metroisjustabus.ticketing.catalogue.api.dto;

import com.metroisjustabus.ticketing.catalogue.TicketType;
import java.util.UUID;

public record StaffTicketTypeResponse(
        UUID id,
        String code,
        String name,
        String price,
        String currency,
        Integer journeyLimit,
        String validityPolicy,
        boolean available) {

    public static StaffTicketTypeResponse from(TicketType type) {
        return new StaffTicketTypeResponse(type.getId(), type.getCode(), type.getName(),
                type.getPriceAmount().toPlainString(), type.getCurrencyCode(),
                type.getJourneyLimit(), type.getValidityPolicy(), type.isAvailable());
    }
}
