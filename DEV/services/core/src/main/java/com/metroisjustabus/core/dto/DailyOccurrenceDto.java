package com.metroisjustabus.core.dto;

import java.sql.Time;
import java.util.UUID;

/**
 * DTO for DailyOccurrence entity responses.
 * Contains expected times at each stop (RF-004).
 * Aligned with design.md API contracts.
 */
public record DailyOccurrenceDto(
    UUID stopId,
    String stopName,
    Time expectedTime,
    int sequenceNumber
) {
    public static DailyOccurrenceDto fromEntity(com.metroisjustabus.core.domain.DailyOccurrence dailyOccurrence) {
        return new DailyOccurrenceDto(
            dailyOccurrence.getStop().getId(),
            dailyOccurrence.getStop().getName(),
            dailyOccurrence.getExpectedTime(),
            dailyOccurrence.getSequenceNumber()
        );
    }
}
