package com.metroisjustabus.core.dto;

import com.metroisjustabus.core.domain.OperationalState;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * DTO for Line entity responses.
 * Includes operationalState computed from active disruptions (RF-011).
 */
public record LineDto(
    UUID id,
    String name,
    String description,
    boolean isActive,
    List<LineStopDto> stops,
    OperationalState operationalState,
    Instant createdAt,
    Instant updatedAt
) {
    public static LineDto fromEntity(com.metroisjustabus.core.domain.Line line) {
        return fromEntity(line, OperationalState.NORMAL);
    }

    public static LineDto fromEntity(com.metroisjustabus.core.domain.Line line, OperationalState operationalState) {
        List<LineStopDto> stops = line.getStops() != null
            ? line.getStops().stream()
                .filter(lineStop -> lineStop.getStop().isActive())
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
            operationalState,
            line.getCreatedAt(),
            line.getUpdatedAt()
        );
    }

    public static LineDto summaryFromEntity(com.metroisjustabus.core.domain.Line line) {
        return summaryFromEntity(line, OperationalState.NORMAL);
    }

    public static LineDto summaryFromEntity(com.metroisjustabus.core.domain.Line line, OperationalState operationalState) {
        return new LineDto(
            line.getId(),
            line.getName(),
            line.getDescription(),
            line.isActive(),
            List.of(),
            operationalState,
            line.getCreatedAt(),
            line.getUpdatedAt()
        );
    }
}
