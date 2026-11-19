package com.metroisjustabus.core.dto;

import java.sql.Time;
import java.util.UUID;

/**
 * DTO for TripStopTime entity responses.
 * Contains expected times at each stop (RF-004).
 * Aligned with design.md API contracts.
 */
public record TripStopTimeDto(
    UUID stopId,
    String stopName,
    Time expectedTime,
    int sequenceNumber
) {
    public static TripStopTimeDto fromEntity(com.metroisjustabus.core.domain.TripStopTime tripStopTime) {
        return new TripStopTimeDto(
            tripStopTime.getStop().getId(),
            tripStopTime.getStop().getName(),
            tripStopTime.getExpectedTime(),
            tripStopTime.getSequenceNumber()
        );
    }
}
