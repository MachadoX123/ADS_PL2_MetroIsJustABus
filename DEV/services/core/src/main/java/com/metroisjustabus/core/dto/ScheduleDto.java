package com.metroisjustabus.core.dto;

import com.metroisjustabus.core.domain.DayOfWeek;
import com.metroisjustabus.core.domain.OperationalCondition;
import com.metroisjustabus.core.domain.OperationalState;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * DTO for Schedule entity responses.
 * Includes operationalState computed from active disruptions (RF-011).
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
    OperationalState operationalState,
    Instant createdAt,
    Instant updatedAt
) {
    public static ScheduleDto fromEntity(com.metroisjustabus.core.domain.Schedule schedule) {
        return fromEntity(schedule, OperationalState.NORMAL, false);
    }

    public static ScheduleDto fromEntity(com.metroisjustabus.core.domain.Schedule schedule, OperationalState operationalState) {
        return fromEntity(schedule, operationalState, true);
    }

    public static ScheduleDto fromEntity(com.metroisjustabus.core.domain.Schedule schedule, OperationalState operationalState, boolean includeTrips) {
        List<PlannedTripDto> plannedTrips = (includeTrips && schedule.getPlannedTrips() != null)
            ? schedule.getPlannedTrips().stream()
                .filter(com.metroisjustabus.core.domain.PlannedTrip::isActive)
                .map(PlannedTripDto::fromEntity)
                .sorted(PlannedTripDto.BY_DEPARTURE_TIME)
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
            operationalState,
            schedule.getCreatedAt(),
            schedule.getUpdatedAt()
        );
    }

    public static ScheduleDto summaryFromEntity(com.metroisjustabus.core.domain.Schedule schedule) {
        return summaryFromEntity(schedule, OperationalState.NORMAL);
    }

    public static ScheduleDto summaryFromEntity(com.metroisjustabus.core.domain.Schedule schedule, OperationalState operationalState) {
        return new ScheduleDto(
            schedule.getId(),
            schedule.getLine().getId(),
            schedule.getLine().getName(),
            schedule.getName(),
            schedule.getDayOfWeek(),
            schedule.getOperationalCondition(),
            schedule.isActive(),
            List.of(),
            operationalState,
            schedule.getCreatedAt(),
            schedule.getUpdatedAt()
        );
    }
}
