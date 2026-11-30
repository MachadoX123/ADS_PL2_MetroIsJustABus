package com.metroisjustabus.core.dto;

import com.metroisjustabus.core.domain.OperationalState;

import java.sql.Time;
import java.util.UUID;

/**
 * DTO for DailyOccurrence entity responses.
 * Contains expected times at each stop (RF-004) and operational state (RF-013).
 */
public record DailyOccurrenceDto(
    UUID stopId,
    String stopName,
    Time expectedTime,
    int sequenceNumber,
    OperationalState operationalState
) {
    public static DailyOccurrenceDto fromEntity(com.metroisjustabus.core.domain.DailyOccurrence dailyOccurrence) {
        return fromEntity(dailyOccurrence, OperationalState.NORMAL);
    }

    public static DailyOccurrenceDto fromEntity(com.metroisjustabus.core.domain.DailyOccurrence dailyOccurrence, OperationalState operationalState) {
        return new DailyOccurrenceDto(
            dailyOccurrence.getStop().getId(),
            dailyOccurrence.getStop().getName(),
            dailyOccurrence.getExpectedTime(),
            dailyOccurrence.getSequenceNumber(),
            operationalState
        );
    }
}
