package com.metroisjustabus.ticketing.validation.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.UUID;

public record CreateTicketValidationRequest(
        @NotNull(message = "ticketId is required") UUID ticketId,
        @NotNull(message = "plannedTripId is required") UUID plannedTripId,
        @NotNull(message = "serviceDate is required")
        @Pattern(regexp = "[0-9]{4}-[0-9]{2}-[0-9]{2}", message = "serviceDate must use YYYY-MM-DD")
        String serviceDate) { }
