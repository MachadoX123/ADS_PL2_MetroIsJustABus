package com.metroisjustabus.core.dto;

import com.metroisjustabus.core.domain.DayOfWeek;
import com.metroisjustabus.core.domain.OperationalCondition;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * DTO for Schedule entity responses.
 * Aligned with design.md API contracts.
 */
public record ScheduleDto(
    UUID id,
    UUID lineId,
    String lineName,
    String name,
    DayOfWeek dayOfWeek,
    OperationalCondition operationalCondition,
    boolean isActive,
    List<PlannedTripDto> plannedTrips,
    Instant createdAt,
    Instant updatedAt
) {
    public static ScheduleDto fromEntity(com.metroisjustabus.core.domain.Schedule schedule) {
        List<PlannedTripDto> plannedTrips = schedule.getPlannedTrips() != null
            ? schedule.getPlannedTrips().stream()
                .map(PlannedTripDto::fromEntity)
                .toList()
            : List.of();
        
        return new ScheduleDto(
            schedule.getId(),
            schedule.getLine().getId(),
            schedule.getLine().getName(),
            schedule.getName(),
            schedule.getDayOfWeek(),
            schedule.getOperationalCondition(),
            schedule.isActive(),
            plannedTrips,
            schedule.getCreatedAt(),
            schedule.getUpdatedAt()
        );
    }

    public static ScheduleDto summaryFromEntity(com.metroisjustabus.core.domain.Schedule schedule) {
        return new ScheduleDto(
            schedule.getId(),
            schedule.getLine().getId(),
            schedule.getLine().getName(),
            schedule.getName(),
            schedule.getDayOfWeek(),
            schedule.getOperationalCondition(),
            schedule.isActive(),
            List.of(), // Exclude plannedTrips for summary
            schedule.getCreatedAt(),
            schedule.getUpdatedAt()
        );
    }
}
