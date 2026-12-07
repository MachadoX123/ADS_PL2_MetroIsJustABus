package com.metroisjustabus.ticketing.validation.api.dto;

import java.time.Instant;
import java.util.UUID;

public record TicketValidationResponse(UUID validationId, UUID ticketId, UUID occurrenceId,
                                       Instant validatedAt, String outcome) { }
