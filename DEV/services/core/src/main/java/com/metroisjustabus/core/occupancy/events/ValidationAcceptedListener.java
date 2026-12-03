package com.metroisjustabus.core.occupancy.events;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;
import com.metroisjustabus.core.service.TripOccupancyService;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.RecoverableDataAccessException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.retry.support.RetryTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.CannotCreateTransactionException;

@Component
@ConditionalOnProperty(name = "core.occupancy.events.enabled", havingValue = "true")
class ValidationAcceptedListener {

    private static final Logger LOG = LoggerFactory.getLogger(ValidationAcceptedListener.class);
    private final ObjectReader reader;
    private final TripOccupancyService occupancy;
    private final RetryTemplate retry = RetryTemplate.builder()
            .maxAttempts(3)
            .exponentialBackoff(500, 2, 1000)
            .retryOn(TransientDataAccessException.class)
            .retryOn(RecoverableDataAccessException.class)
            .retryOn(CannotCreateTransactionException.class)
            .build();

    ValidationAcceptedListener(ObjectMapper objectMapper, TripOccupancyService occupancy) {
        this.reader = objectMapper.readerFor(ValidationAccepted.class)
                .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
        this.occupancy = occupancy;
    }

    @RabbitListener(id = OccupancyMessagingConfiguration.LISTENER,
            queues = OccupancyMessagingConfiguration.QUEUE, containerFactory = "occupancyListenerFactory")
    public void onValidationAccepted(Message message) {
        try {
            ValidationAccepted event = parse(message);
            // Each call enters the service's own transaction; the listener returns after commit.
            retry.execute(context -> occupancy.recordAcceptedValidation(event.occurrenceId(), event.validationId()));
        } catch (IOException | RuntimeException failure) {
            LOG.warn("Occupancy event moved to DLQ message_id={} correlation_id={} reason={}",
                    message.getMessageProperties().getMessageId(),
                    message.getMessageProperties().getHeader("X-Correlation-ID"), failure.getClass().getSimpleName());
            throw new AmqpRejectAndDontRequeueException("Could not apply accepted validation", failure);
        }
    }

    private ValidationAccepted parse(Message message) throws IOException {
        ValidationAccepted event = reader.readValue(message.getBody());
        if (event == null || event.schemaVersion() == null || !event.schemaVersion().isInt()
                || event.schemaVersion().intValue() != 1 || event.validationId() == null || event.occurrenceId() == null
                || !event.validationId().toString().equals(message.getMessageProperties().getMessageId())) {
            throw new IllegalArgumentException("Invalid accepted validation event envelope");
        }
        return event;
    }

    private record ValidationAccepted(JsonNode schemaVersion, UUID validationId, UUID occurrenceId) {
    }
}
