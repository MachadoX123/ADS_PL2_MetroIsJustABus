package com.metroisjustabus.ticketing.validation.reporting;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ValidationActivityReport(
        List<Item> items,
        int page,
        int size,
        long totalValidations,
        long distinctTickets) {

    public record Item(
            UUID validationId,
            Instant validatedAt,
            UUID plannedTripId,
            LocalDate serviceDate,
            UUID ticketTypeId,
            String ticketTypeCode,
            String ticketTypeName) { }
}
