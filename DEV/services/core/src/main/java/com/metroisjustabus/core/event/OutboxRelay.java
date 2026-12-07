package com.metroisjustabus.core.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Transactional outbox relay: publishes pending event_outbox rows to RabbitMQ
 * and marks them published. Guarantees events survive a broker outage at
 * publish time (RNF-005, RNF-008).
 */
@Component
@ConditionalOnProperty(name = "core.outbox.relay.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final EventOutboxRepository outboxRepository;
    private final RabbitTemplate rabbitTemplate;

    public OutboxRelay(EventOutboxRepository outboxRepository, RabbitTemplate rabbitTemplate) {
        this.outboxRepository = outboxRepository;
        this.rabbitTemplate = rabbitTemplate;
    }

    @Scheduled(fixedDelayString = "${core.outbox.relay.interval-ms:5000}")
    @Transactional
    public void publishPendingEvents() {
        List<EventOutbox> pending = outboxRepository.findUnpublished();
        for (EventOutbox event : pending) {
            try {
                rabbitTemplate.convertAndSend(DisruptionEventPublisher.EXCHANGE,
                        routingKey(event.getEventType()), event.getPayload());
                event.setPublished(true);
                event.setPublishedAt(Instant.now());
                outboxRepository.save(event);
                log.info("Outbox relayed event {} ({})", event.getEventId(), event.getEventType());
            } catch (Exception e) {
                log.warn("Outbox relay failed for event {}: {}", event.getEventId(), e.getMessage());
            }
        }
    }

    private String routingKey(String eventType) {
        return eventType.toLowerCase().replace("_", ".");
    }
}
