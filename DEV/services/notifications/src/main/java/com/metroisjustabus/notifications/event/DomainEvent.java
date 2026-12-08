package com.metroisjustabus.notifications.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Domain event consumed from RabbitMQ. Version 1 used single line and trip targets. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DomainEvent(
        UUID eventId, String eventType, Instant timestamp, String targetType, UUID targetId, UUID lineId,
        List<UUID> stopIds, UUID plannedTripId, String details, Integer schemaVersion, List<UUID> lineIds,
        List<UUID> plannedTripIds, List<OccurrenceImpact> occurrenceImpact
) {
    public DomainEvent(UUID eventId, String eventType, Instant timestamp, String targetType, UUID targetId,
                       UUID lineId, List<UUID> stopIds, UUID plannedTripId, String details) {
        this(eventId, eventType, timestamp, targetType, targetId, lineId, stopIds, plannedTripId,
                details, null, null, null, null);
    }

    boolean hasPublishedTargets() {
        return schemaVersion != null && schemaVersion >= 2;
    }

    public record OccurrenceImpact(UUID plannedTripId, DayOfWeek dayOfWeek, LocalDate fromDate,
                                   LocalDate throughDate) {
        boolean includes(UUID trip, LocalDate date) {
            return plannedTripId.equals(trip) && dayOfWeek == date.getDayOfWeek()
                    && !date.isBefore(fromDate) && (throughDate == null || !date.isAfter(throughDate));
        }
    }
}
