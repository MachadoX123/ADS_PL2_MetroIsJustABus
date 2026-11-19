package com.metroisjustabus.core.dto;

import java.util.UUID;

/**
 * DTO for LineStop entity responses.
 * Aligned with design.md API contracts.
 */
public record LineStopDto(
    UUID stopId,
    String stopName,
    int sequenceNumber
) {
    public static LineStopDto fromEntity(com.metroisjustabus.core.domain.LineStop lineStop) {
        return new LineStopDto(
            lineStop.getStop().getId(),
            lineStop.getStop().getName(),
            lineStop.getSequenceNumber()
        );
    }
}
