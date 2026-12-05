package com.metroisjustabus.core.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Publishes domain events to RabbitMQ via the transactional outbox pattern.
 * Events are first persisted in event_outbox within the same DB transaction,
 * then relayed asynchronously to the broker.
 */
@Service
public class DisruptionEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(DisruptionEventPublisher.class);
    public static final String EXCHANGE = "metro.events";

    private final EventOutboxRepository outboxRepository;
    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    public DisruptionEventPublisher(
            EventOutboxRepository outboxRepository,
            RabbitTemplate rabbitTemplate,
            ObjectMapper objectMapper) {
        this.outboxRepository = outboxRepository;
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void publishDisruptionCreated(UUID disruptionId, String targetType, UUID targetId,
                                         UUID lineId, List<UUID> stopIds, UUID plannedTripId,
                                         String details) {
        publish("DISRUPTION_CREATED", disruptionId, targetType, targetId, lineId, stopIds, plannedTripId, details);
    }

    @Transactional
    public void publishDisruptionUpdated(UUID disruptionId, String targetType, UUID targetId,
                                         UUID lineId, List<UUID> stopIds, UUID plannedTripId,
                                         String details) {
        publish("DISRUPTION_UPDATED", disruptionId, targetType, targetId, lineId, stopIds, plannedTripId, details);
    }

    @Transactional
    public void publishDisruptionResolved(UUID disruptionId, String targetType, UUID targetId,
                                          UUID lineId, List<UUID> stopIds, UUID plannedTripId,
                                          String details) {
        publish("DISRUPTION_RESOLVED", disruptionId, targetType, targetId, lineId, stopIds, plannedTripId, details);
    }

    /**
     * Publishes a ScheduleChanged event (RF-043). Wired when schedule management (RF-049) lands.
     */
    @Transactional
    public void publishScheduleChanged(UUID scheduleId, UUID lineId, String details) {
        publish("SCHEDULE_CHANGED", scheduleId, "LINE", lineId, lineId, List.of(), null, details);
    }

    /**
     * Publishes an OccupancyChanged event (RF-044, Could). details should indicate HIGH or FULL.
     */
    @Transactional
    public void publishOccupancyChanged(UUID plannedTripId, UUID lineId, String details) {
        publish("OCCUPANCY_ALERT", UUID.randomUUID(), "TRIP", plannedTripId, lineId, List.of(), plannedTripId, details);
    }

    private void publish(String eventType, UUID disruptionId, String targetType, UUID targetId,
                         UUID lineId, List<UUID> stopIds, UUID plannedTripId, String details) {
        try {
            UUID eventId = UUID.randomUUID();
            var payload = objectMapper.writeValueAsString(new EventPayload(
                eventId, eventType, Instant.now().toString(), targetType, targetId,
                lineId, stopIds, plannedTripId, details));
            outboxRepository.save(new EventOutbox(eventId, eventType, payload));
            // Immediately relay to broker (best-effort; outbox relay handles retries)
            rabbitTemplate.convertAndSend(EXCHANGE, eventType.toLowerCase().replace("_", "."), payload);
            log.info("Published {} event {} for disruption {}", eventType, eventId, disruptionId);
        } catch (Exception e) {
            log.error("Failed to publish {} event for disruption {}: {}", eventType, disruptionId, e.getMessage());
        }
    }

    private record EventPayload(
        UUID eventId, String eventType, String timestamp, String targetType, UUID targetId,
        UUID lineId, List<UUID> stopIds, UUID plannedTripId, String details
    ) { }
}
