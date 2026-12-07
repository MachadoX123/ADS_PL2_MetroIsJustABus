package com.metroisjustabus.core.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.metroisjustabus.core.event.OperationalImpact.OccurrenceImpact;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
@Transactional(propagation = Propagation.MANDATORY)
public class OperationalEventPublisher {

    static final String CORRELATION_HEADER = "X-Correlation-ID";

    private final EventOutboxRepository outbox;
    private final ObjectMapper json;

    public OperationalEventPublisher(EventOutboxRepository outbox, ObjectMapper json) {
        this.outbox = outbox;
        this.json = json;
    }

    public void scheduleChanged(UUID sourceId, OperationalImpact impact, String details) {
        if (!impact.equals(OperationalImpact.EMPTY)) {
            UUID lineId = impact.lineIds().stream().findFirst().orElseThrow();
            stageChange("SCHEDULE_CHANGED", sourceId, "LINE", lineId, impact, details);
        }
    }

    public void stageChange(String eventType, UUID sourceId, String targetType, UUID targetId,
                            OperationalImpact impact, String details) {
        List<UUID> lineIds = impact.lineIds().stream().sorted().toList();
        List<UUID> tripIds = impact.occurrenceImpact().stream().map(OccurrenceImpact::plannedTripId)
                .distinct().sorted().toList();
        store(new EventPayload(UUID.randomUUID(), eventType, Instant.now(), targetType, targetId,
                lineIds.isEmpty() ? null : lineIds.getFirst(), impact.stopIds().stream().sorted().toList(),
                tripIds.isEmpty() ? null : tripIds.getFirst(), details, 2, sourceId, correlationId(),
                lineIds, tripIds, List.copyOf(impact.occurrenceImpact())));
    }

    public void publishOccupancyChanged(UUID plannedTripId, UUID lineId, String details) {
        store(new EventPayload(UUID.randomUUID(), "OCCUPANCY_ALERT", Instant.now(),
                "TRIP", plannedTripId, lineId, List.of(), plannedTripId, details,
                1, plannedTripId, correlationId(), null, null, null));
    }

    private void store(EventPayload event) {
        try {
            outbox.save(new EventOutbox(event.eventId(), event.eventType(), json.writeValueAsString(event)));
        } catch (JsonProcessingException failure) {
            throw new IllegalStateException("Could not serialize operational event " + event.eventId(), failure);
        }
    }

    private static String correlationId() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            String id = attributes.getRequest().getHeader(CORRELATION_HEADER);
            if (id != null && id.matches("[A-Za-z0-9._:-]{1,128}")) {
                return id;
            }
        }
        return null;
    }

    private record EventPayload(
            UUID eventId, String eventType, Instant timestamp, String targetType, UUID targetId, UUID lineId,
            List<UUID> stopIds, UUID plannedTripId, String details, int schemaVersion, UUID sourceId,
            String correlationId, List<UUID> lineIds, List<UUID> plannedTripIds, List<OccurrenceImpact> occurrenceImpact
    ) { }
}
