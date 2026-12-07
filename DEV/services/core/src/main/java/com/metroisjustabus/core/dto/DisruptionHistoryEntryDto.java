package com.metroisjustabus.core.dto;

import com.metroisjustabus.core.domain.DisruptionHistory;
import com.metroisjustabus.core.domain.DisruptionHistoryEventType;
import com.metroisjustabus.core.domain.DisruptionScope;
import com.metroisjustabus.core.domain.DisruptionStatus;
import com.metroisjustabus.core.domain.DisruptionType;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Immutable revision snapshot returned when inspecting disruption history (RF-055).
 */
public record DisruptionHistoryEntryDto(
    UUID id,
    UUID disruptionId,
    int version,
    DisruptionHistoryEventType eventType,
    DisruptionType type,
    String message,
    DisruptionScope scopeType,
    UUID lineId,
    String lineName,
    List<UUID> stopIds,
    UUID plannedTripId,
    String plannedTripLabel,
    Instant startTime,
    Instant endTime,
    DisruptionStatus status,
    Instant resolvedAt,
    UUID changedBy,
    Instant changedAt
) {
    public static DisruptionHistoryEntryDto fromEntity(DisruptionHistory entry) {
        return new DisruptionHistoryEntryDto(
            entry.getId(),
            entry.getDisruptionId(),
            entry.getVersion(),
            entry.getEventType(),
            entry.getType(),
            entry.getMessage(),
            entry.getScopeType(),
            entry.getLineId(),
            entry.getLineName(),
            entry.getStopIds(),
            entry.getPlannedTripId(),
            entry.getPlannedTripLabel(),
            entry.getStartTime(),
            entry.getEndTime(),
            entry.getStatus(),
            entry.getResolvedAt(),
            entry.getChangedBy() != null ? entry.getChangedBy().getId() : null,
            entry.getChangedAt()
        );
    }
}
