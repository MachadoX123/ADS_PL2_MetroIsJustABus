package com.metroisjustabus.ticketing.validation.events;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class ValidationOutboxPublisher {

    static final String EXCHANGE = "ticketing.validation.events";
    static final String ACCEPTED = "validation.accepted";
    private static final Logger LOG = LoggerFactory.getLogger(ValidationOutboxPublisher.class);
    private static final int BATCH_SIZE = 25;
    private static final int CONFIRM_TIMEOUT_SECONDS = 3;

    private final JdbcTemplate jdbc;
    private final RabbitTemplate rabbit;
    private final ObjectMapper json;
    private final TransactionTemplate transaction;

    public ValidationOutboxPublisher(JdbcTemplate jdbc, RabbitTemplate rabbit, ObjectMapper json,
                                     PlatformTransactionManager manager) {
        this.jdbc = jdbc;
        this.rabbit = rabbit;
        this.json = json;
        this.transaction = new TransactionTemplate(manager);
    }

    public void publishPending() {
        for (int index = 0; index < BATCH_SIZE; index++) {
            if (!Boolean.TRUE.equals(transaction.execute(status -> publishNext()))) {
                return;
            }
        }
    }

    private boolean publishNext() {
        Pending event = jdbc.query("""
                SELECT id, occurrence_id, correlation_id FROM validation_event_outbox
                WHERE published_at IS NULL AND next_attempt_at <= CURRENT_TIMESTAMP
                ORDER BY next_attempt_at, created_at, id
                LIMIT 1 FOR UPDATE SKIP LOCKED
                """, rows -> {
                    if (rows.next()) {
                        return new Pending(rows.getObject("id", UUID.class),
                                rows.getObject("occurrence_id", UUID.class), rows.getString("correlation_id"));
                    }
                    return null;
                });
        if (event == null) {
            return false;
        }

        if (publish(event)) {
            jdbc.update("""
                    UPDATE validation_event_outbox
                    SET published_at = clock_timestamp(), updated_at = clock_timestamp()
                    WHERE id = ?
                    """, event.validationId());
            return true;
        }

        jdbc.update("""
                UPDATE validation_event_outbox
                SET next_attempt_at = clock_timestamp() + INTERVAL '5 seconds', updated_at = clock_timestamp()
                WHERE id = ?
                """, event.validationId());
        return false;
    }

    private boolean publish(Pending event) {
        MessageProperties properties = new MessageProperties();
        properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        properties.setMessageId(event.validationId().toString());
        if (event.correlationId() != null) {
            properties.setHeader("X-Correlation-ID", event.correlationId());
        }

        // The AMQP message ID is stable. Each publish attempt has an independent confirm ID.
        CorrelationData attempt = new CorrelationData();
        try {
            byte[] body = json.writeValueAsBytes(new ValidationAccepted(1, event.validationId(), event.occurrenceId()));
            rabbit.send(EXCHANGE, ACCEPTED, new Message(body, properties), attempt);
            CorrelationData.Confirm confirm = attempt.getFuture().get(CONFIRM_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (confirm.isAck() && attempt.getReturned() == null) {
                return true;
            }
            pending(event, attempt.getReturned() == null ? "not confirmed" : "no route");
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            pending(event, "interrupted");
        } catch (AmqpException | ExecutionException | TimeoutException | JsonProcessingException failure) {
            pending(event, failure.getClass().getSimpleName());
        }
        return false;
    }

    private static void pending(Pending event, String reason) {
        LOG.warn("Validation event remains pending validation_id={} correlation_id={} reason={}",
                event.validationId(), event.correlationId(), reason);
    }

    private record Pending(UUID validationId, UUID occurrenceId, String correlationId) {
    }

    private record ValidationAccepted(int schemaVersion, UUID validationId, UUID occurrenceId) {
    }
}
