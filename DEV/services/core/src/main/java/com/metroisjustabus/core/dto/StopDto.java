package com.metroisjustabus.core.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * DTO for Stop entity responses.
 * Aligned with design.md API contracts.
 */
public record StopDto(
    UUID id,
    String name,
    double latitude,
    double longitude,
    String description,
    List<UUID> lineIds,
    Instant createdAt,
    Instant updatedAt
) {
    public static StopDto fromEntity(com.metroisjustabus.core.domain.Stop stop) {
        List<UUID> lineIds = stop.getLineStops() != null
            ? stop.getLineStops().stream()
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
            stop.getCreatedAt(),
            stop.getUpdatedAt()
        );
    }

    public static StopDto summaryFromEntity(com.metroisjustabus.core.domain.Stop stop) {
        return new StopDto(
            stop.getId(),
            stop.getName(),
            stop.getLatitude(),
            stop.getLongitude(),
            stop.getDescription(),
            List.of(), // Exclude lineIds for summary
            stop.getCreatedAt(),
            stop.getUpdatedAt()
        );
    }
}
