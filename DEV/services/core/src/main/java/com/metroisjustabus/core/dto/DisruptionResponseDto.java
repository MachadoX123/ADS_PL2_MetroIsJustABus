package com.metroisjustabus.core.dto;

import com.metroisjustabus.core.domain.Disruption;
import com.metroisjustabus.core.domain.DisruptionScope;
import com.metroisjustabus.core.domain.DisruptionStatus;
import com.metroisjustabus.core.domain.DisruptionType;
import com.metroisjustabus.core.domain.Stop;
import com.metroisjustabus.core.domain.StopRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Response DTO for a disruption (RF-007, RF-009, RF-011).
 * Includes human-readable names (lineName, stopNames, tripLabel) so clients
 * never need to display raw UUIDs as the primary identifier.
 */
public record DisruptionResponseDto(
    UUID id,
    DisruptionType type,
    String message,
    DisruptionScope scopeType,
    UUID lineId,
    String lineName,
    List<UUID> stopIds,
    List<String> stopNames,
    UUID plannedTripId,
    String plannedTripLabel,
    Instant startTime,
    Instant endTime,
    DisruptionStatus status,
    Instant resolvedAt,
    UUID createdBy,
    Instant createdAt,
    Instant updatedAt
) {
    public static DisruptionResponseDto fromEntity(Disruption d) {
        return fromEntity(d, null);
    }

    public static DisruptionResponseDto fromEntity(Disruption d, StopRepository stopRepository) {
        String lineName = d.getLine() != null ? d.getLine().getName() : null;

        List<String> stopNames = null;
        if (d.getStopIds() != null && !d.getStopIds().isEmpty() && stopRepository != null) {
            var namesById = stopRepository.findAllById(d.getStopIds()).stream()
                    .collect(Collectors.toMap(Stop::getId, Stop::getName));
            stopNames = d.getStopIds().stream()
                    .map(id -> namesById.getOrDefault(id, String.valueOf(id)))
                    .toList();
        }

        String tripLabel = null;
        if (d.getPlannedTrip() != null) {
            var trip = d.getPlannedTrip();
            var schedule = trip.getSchedule();
            tripLabel = (schedule != null ? schedule.getName() + " — " : "") +
                    "Trip " + trip.getTripNumber() + " (" + trip.getDirection() + ")";
        }

        return new DisruptionResponseDto(
            d.getId(),
            d.getType(),
            d.getMessage(),
            d.getScopeType(),
            d.getLine() != null ? d.getLine().getId() : null,
            lineName,
            d.getStopIds(),
            stopNames,
            d.getPlannedTrip() != null ? d.getPlannedTrip().getId() : null,
            tripLabel,
            d.getStartTime(),
            d.getEndTime(),
            d.getStatus(),
            d.getResolvedAt(),
            d.getCreatedBy() != null ? d.getCreatedBy().getId() : null,
            d.getCreatedAt(),
            d.getUpdatedAt()
        );
    }
}
