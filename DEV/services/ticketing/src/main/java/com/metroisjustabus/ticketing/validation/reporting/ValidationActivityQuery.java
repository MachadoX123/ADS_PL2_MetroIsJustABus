package com.metroisjustabus.ticketing.validation.reporting;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;

public record ValidationActivityQuery(
        @NotNull Instant from,
        @NotNull Instant to,
        UUID lineId,
        UUID plannedTripId,
        UUID ticketTypeId,
        @Min(0) Integer page,
        @Min(1) @Max(100) Integer size) {

    public ValidationActivityQuery {
        page = page == null ? 0 : page;
        size = size == null ? 50 : size;
    }
}
