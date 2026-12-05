package com.metroisjustabus.notifications.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Consumes domain events from RabbitMQ and delegates to the matching engine.
 * At-least-once: manual ACK mode via default container factory.
 */
@Component
public class DomainEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(DomainEventConsumer.class);

    private final NotificationMatchingEngine matchingEngine;
    private final ObjectMapper objectMapper;

    public DomainEventConsumer(NotificationMatchingEngine matchingEngine, ObjectMapper objectMapper) {
        this.matchingEngine = matchingEngine;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE)
    public void onEvent(String message) {
        try {
            DomainEvent event = objectMapper.readValue(message, DomainEvent.class);
            log.info("Received event {} of type {}", event.eventId(), event.eventType());
            matchingEngine.processEvent(event);
        } catch (Exception e) {
            log.error("Failed to process event: {}", e.getMessage(), e);
            throw new RuntimeException("Event processing failed", e);
        }
    }
}
