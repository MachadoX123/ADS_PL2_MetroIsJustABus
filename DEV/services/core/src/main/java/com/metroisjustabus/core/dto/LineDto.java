package com.metroisjustabus.core.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * DTO for Line entity responses.
 * Aligned with design.md API contracts.
 */
public record LineDto(
    UUID id,
    String name,
    String description,
    boolean isActive,
    List<LineStopDto> stops,
    Instant createdAt,
    Instant updatedAt
) {
    public static LineDto fromEntity(com.metroisjustabus.core.domain.Line line) {
        List<LineStopDto> stops = line.getStops() != null
            ? line.getStops().stream()
                .sorted((a, b) -> Integer.compare(a.getSequenceNumber(), b.getSequenceNumber()))
                .map(LineStopDto::fromEntity)
                .toList()
            : List.of();
        
        return new LineDto(
            line.getId(),
            line.getName(),
            line.getDescription(),
            line.isActive(),
            stops,
            line.getCreatedAt(),
            line.getUpdatedAt()
        );
    }

    public static LineDto summaryFromEntity(com.metroisjustabus.core.domain.Line line) {
        return new LineDto(
            line.getId(),
            line.getName(),
            line.getDescription(),
            line.isActive(),
            List.of(), // Exclude stops for summary
            line.getCreatedAt(),
            line.getUpdatedAt()
        );
    }
}
