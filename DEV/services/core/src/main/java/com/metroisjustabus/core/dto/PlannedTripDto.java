package com.metroisjustabus.core.dto;

import com.metroisjustabus.core.domain.Direction;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * DTO for PlannedTrip entity responses.
 * Aligned with design.md API contracts.
 */
public record PlannedTripDto(
    UUID id,
    UUID scheduleId,
    String tripNumber,
    int capacity,
    Direction direction,
    List<DailyOccurrenceDto> dailyOccurrences,
    Instant createdAt,
    Instant updatedAt
) {
    public static PlannedTripDto fromEntity(com.metroisjustabus.core.domain.PlannedTrip plannedTrip) {
        List<DailyOccurrenceDto> dailyOccurrences = plannedTrip.getDailyOccurrences() != null
            ? plannedTrip.getDailyOccurrences().stream()
                .sorted((a, b) -> Integer.compare(a.getSequenceNumber(), b.getSequenceNumber()))
                .map(DailyOccurrenceDto::fromEntity)
                .toList()
            : List.of();
        
        return new PlannedTripDto(
            plannedTrip.getId(),
            plannedTrip.getSchedule().getId(),
            plannedTrip.getTripNumber(),
            plannedTrip.getCapacity(),
            plannedTrip.getDirection(),
            dailyOccurrences,
            plannedTrip.getCreatedAt(),
            plannedTrip.getUpdatedAt()
        );
    }

    public static PlannedTripDto summaryFromEntity(com.metroisjustabus.core.domain.PlannedTrip plannedTrip) {
        return new PlannedTripDto(
            plannedTrip.getId(),
            plannedTrip.getSchedule().getId(),
            plannedTrip.getTripNumber(),
            plannedTrip.getCapacity(),
            plannedTrip.getDirection(),
            List.of(), // Exclude dailyOccurrences for summary
            plannedTrip.getCreatedAt(),
            plannedTrip.getUpdatedAt()
        );
    }
}
