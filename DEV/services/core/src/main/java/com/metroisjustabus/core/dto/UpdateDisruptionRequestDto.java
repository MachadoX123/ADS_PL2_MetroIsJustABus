package com.metroisjustabus.core.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Request DTO for partially updating an existing disruption (RF-009).
 * All fields are optional; only provided fields are updated.
 */
public record UpdateDisruptionRequestDto(
    String message,
    List<UUID> stopIds,
    UUID lineId,
    UUID plannedTripId,
    Instant startTime,
    Instant endTime
) {}
