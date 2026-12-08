package com.metroisjustabus.core.dto;

import com.metroisjustabus.core.domain.OperationalState;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * DTO for Stop entity responses.
 * Includes operationalState computed from active disruptions (RF-011).
 */
public record StopDto(
    UUID id,
    String name,
    double latitude,
    double longitude,
    String description,
    List<UUID> lineIds,
    OperationalState operationalState,
    Instant createdAt,
    Instant updatedAt
) {
    public static StopDto fromEntity(com.metroisjustabus.core.domain.Stop stop) {
        return fromEntity(stop, OperationalState.NORMAL);
    }

    public static StopDto fromEntity(com.metroisjustabus.core.domain.Stop stop, OperationalState operationalState) {
        List<UUID> lineIds = stop.getLineStops() != null
            ? stop.getLineStops().stream()
                .filter(lineStop -> lineStop.getLine().isActive())
                .map(ls -> ls.getLine().getId())
                .toList()
            : List.of();

        return new StopDto(
            stop.getId(),
            stop.getName(),
            stop.getLatitude(),
            stop.getLongitude(),
            stop.getDescription(),
            lineIds,
            operationalState,
            stop.getCreatedAt(),
            stop.getUpdatedAt()
        );
    }

    public static StopDto summaryFromEntity(com.metroisjustabus.core.domain.Stop stop) {
        return summaryFromEntity(stop, OperationalState.NORMAL);
    }

    public static StopDto summaryFromEntity(com.metroisjustabus.core.domain.Stop stop, OperationalState operationalState) {
        return new StopDto(
            stop.getId(),
            stop.getName(),
            stop.getLatitude(),
            stop.getLongitude(),
            stop.getDescription(),
            List.of(),
            operationalState,
            stop.getCreatedAt(),
            stop.getUpdatedAt()
        );
    }
}
