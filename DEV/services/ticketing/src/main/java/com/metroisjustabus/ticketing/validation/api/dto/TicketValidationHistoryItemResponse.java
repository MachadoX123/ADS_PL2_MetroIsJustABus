package com.metroisjustabus.ticketing.validation.api.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Immutable historical validation entry returned to operational staff (RF-056). */
public record TicketValidationHistoryItemResponse(
        UUID validationId,
        UUID ticketId,
        String ticketTypeCode,
        String ticketTypeName,
        UUID occurrenceId,
        UUID plannedTripId,
        LocalDate serviceDate,
        UUID operatorId,
        Instant validatedAt,
        String outcome) { }
