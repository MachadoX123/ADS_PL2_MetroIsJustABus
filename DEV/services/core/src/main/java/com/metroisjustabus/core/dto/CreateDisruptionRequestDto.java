package com.metroisjustabus.core.dto;

import com.metroisjustabus.core.domain.DisruptionScope;
import com.metroisjustabus.core.domain.DisruptionType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Request DTO for creating a new disruption (RF-007, RF-008).
 */
public record CreateDisruptionRequestDto(
    @NotNull(message = "Disruption type is required")
    DisruptionType type,

    @NotBlank(message = "Message is required")
    String message,

    @NotNull(message = "Scope type is required")
    DisruptionScope scopeType,

    UUID lineId,
    List<UUID> stopIds,
    UUID plannedTripId,
    Instant startTime,
    Instant endTime
) {}
