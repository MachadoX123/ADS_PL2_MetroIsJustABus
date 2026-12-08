package com.metroisjustabus.notifications.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

/**
 * Consumes domain events from RabbitMQ and delegates to the matching engine.
 * The listener acknowledges after the matching transaction completes.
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
    public void onEvent(String message, @Header(name = "X-Correlation-ID", required = false) String correlationId) {
        String previousCorrelation = MDC.get("correlationId");
        if (correlationId != null) {
            MDC.put("correlationId", correlationId);
        }
        try {
            DomainEvent event = objectMapper.readValue(message, DomainEvent.class);
            log.info("Received event {} of type {} correlation_id={}", event.eventId(), event.eventType(), correlationId);
            matchingEngine.processEvent(event);
        } catch (Exception e) {
            log.error("Failed to process operational event correlation_id={} reason={}",
                    correlationId, e.getClass().getSimpleName());
            throw new IllegalStateException("Event processing failed", e);
        } finally {
            if (previousCorrelation == null) {
                MDC.remove("correlationId");
            } else {
                MDC.put("correlationId", previousCorrelation);
            }
        }
    }
}
