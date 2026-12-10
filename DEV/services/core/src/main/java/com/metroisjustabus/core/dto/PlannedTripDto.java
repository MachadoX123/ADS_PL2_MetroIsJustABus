package com.metroisjustabus.core.dto;

import com.metroisjustabus.core.domain.DailyOccurrence;
import com.metroisjustabus.core.domain.Direction;
import com.metroisjustabus.core.domain.OperationalState;

import java.sql.Time;
import java.time.Instant;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * DTO for PlannedTrip entity responses.
 * Includes operationalState computed from active disruptions (RF-013).
 */
public record PlannedTripDto(
    UUID id,
    UUID scheduleId,
    String tripNumber,
    int capacity,
    Direction direction,
    List<DailyOccurrenceDto> dailyOccurrences,
    OperationalState operationalState,
    Instant createdAt,
    Instant updatedAt
) {
    /** Orders trips chronologically by first stop departure time, then tripNumber and id. */
    public static final Comparator<PlannedTripDto> BY_DEPARTURE_TIME = Comparator
        .<PlannedTripDto, LocalTime>comparing(
            t -> firstDepartureTime(t),
            Comparator.nullsLast(Comparator.naturalOrder()))
        .thenComparing(PlannedTripDto::tripNumber, Comparator.nullsLast(Comparator.naturalOrder()))
        .thenComparing(PlannedTripDto::id, Comparator.nullsLast(Comparator.naturalOrder()));

    private static LocalTime firstDepartureTime(PlannedTripDto trip) {
        if (trip.dailyOccurrences() == null || trip.dailyOccurrences().isEmpty()) {
            return null;
        }
        Time expected = trip.dailyOccurrences().get(0).expectedTime();
        return expected != null ? expected.toLocalTime() : null;
    }
    public static PlannedTripDto fromEntity(com.metroisjustabus.core.domain.PlannedTrip plannedTrip) {
        return fromEntity(plannedTrip, OperationalState.NORMAL);
    }

    public static PlannedTripDto fromEntity(com.metroisjustabus.core.domain.PlannedTrip plannedTrip, OperationalState operationalState) {
        return fromEntity(plannedTrip, operationalState, occ -> OperationalState.NORMAL);
    }

    public static PlannedTripDto fromEntity(com.metroisjustabus.core.domain.PlannedTrip plannedTrip,
                                             OperationalState operationalState,
                                             Function<DailyOccurrence, OperationalState> occurrenceStateFn) {
        List<DailyOccurrenceDto> dailyOccurrences = plannedTrip.getDailyOccurrences() != null
            ? plannedTrip.getDailyOccurrences().stream()
                .sorted((a, b) -> Integer.compare(a.getSequenceNumber(), b.getSequenceNumber()))
                .map(occ -> DailyOccurrenceDto.fromEntity(occ, occurrenceStateFn.apply(occ)))
                .toList()
            : List.of();

        return new PlannedTripDto(
            plannedTrip.getId(),
            plannedTrip.getSchedule().getId(),
            plannedTrip.getTripNumber(),
            plannedTrip.getCapacity(),
            plannedTrip.getDirection(),
            dailyOccurrences,
            operationalState,
            plannedTrip.getCreatedAt(),
            plannedTrip.getUpdatedAt()
        );
    }

    public static PlannedTripDto summaryFromEntity(com.metroisjustabus.core.domain.PlannedTrip plannedTrip) {
        return summaryFromEntity(plannedTrip, OperationalState.NORMAL);
    }

    public static PlannedTripDto summaryFromEntity(com.metroisjustabus.core.domain.PlannedTrip plannedTrip, OperationalState operationalState) {
        return new PlannedTripDto(
            plannedTrip.getId(),
            plannedTrip.getSchedule().getId(),
            plannedTrip.getTripNumber(),
            plannedTrip.getCapacity(),
            plannedTrip.getDirection(),
            List.of(),
            operationalState,
            plannedTrip.getCreatedAt(),
            plannedTrip.getUpdatedAt()
        );
    }
}
