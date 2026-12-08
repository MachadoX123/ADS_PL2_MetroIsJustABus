package com.metroisjustabus.core.event;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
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
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/** Relays committed events and leaves failed or unconfirmed publications pending. */
@Component
@ConditionalOnProperty(name = "core.outbox.relay.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxRelay {

    private static final Logger LOG = LoggerFactory.getLogger(OutboxRelay.class);
    private static final int BATCH_SIZE = 25;
    private static final int CONFIRM_TIMEOUT_SECONDS = 3;

    private final JdbcTemplate jdbc;
    private final RabbitTemplate rabbit;
    private final TransactionTemplate transaction;

    public OutboxRelay(JdbcTemplate jdbc, RabbitTemplate rabbit, PlatformTransactionManager manager) {
        this.jdbc = jdbc;
        this.rabbit = rabbit;
        this.transaction = new TransactionTemplate(manager);
        this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Scheduled(fixedDelayString = "${core.outbox.relay.interval-ms:5000}")
    public void publishPendingEvents() {
        for (int index = 0; index < BATCH_SIZE; index++) {
            if (!Boolean.TRUE.equals(transaction.execute(status -> publishNext()))) {
                return;
            }
        }
    }

    private boolean publishNext() {
        Pending event = jdbc.query("""
                SELECT id, event_id, event_type, payload::text, payload->>'correlationId' AS correlation_id
                FROM event_outbox WHERE NOT published
                ORDER BY created_at, id
                LIMIT 1 FOR UPDATE SKIP LOCKED
                """, rows -> rows.next() ? new Pending(rows.getObject("id", UUID.class),
                    rows.getObject("event_id", UUID.class), rows.getString("event_type"),
                    rows.getString("payload"), rows.getString("correlation_id")) : null);
        if (event == null || !publish(event)) {
            return false;
        }
        jdbc.update("UPDATE event_outbox SET published = TRUE, published_at = clock_timestamp() WHERE id = ?", event.id());
        return true;
    }

    private boolean publish(Pending event) {
        var properties = new MessageProperties();
        properties.setContentType(MessageProperties.CONTENT_TYPE_TEXT_PLAIN);
        properties.setContentEncoding(StandardCharsets.UTF_8.name());
        properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        properties.setMessageId(event.eventId().toString());
        if (event.correlationId() != null) {
            properties.setHeader(OperationalEventPublisher.CORRELATION_HEADER, event.correlationId());
        }
        var attempt = new CorrelationData();
        try {
            String routingKey = event.type().toLowerCase(Locale.ROOT).replace('_', '.');
            rabbit.send(RabbitMQConfig.EXCHANGE, routingKey,
                    new Message(event.payload().getBytes(StandardCharsets.UTF_8), properties), attempt);
            var confirm = attempt.getFuture().get(CONFIRM_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (confirm.isAck() && attempt.getReturned() == null) {
                return true;
            }
            pending(event, attempt.getReturned() == null ? "not confirmed" : "no route");
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            pending(event, "interrupted");
        } catch (AmqpException | ExecutionException | TimeoutException failure) {
            pending(event, failure.getClass().getSimpleName());
        }
        return false;
    }

    private static void pending(Pending event, String reason) {
        LOG.warn("Operational event remains pending event_id={} correlation_id={} reason={}",
                event.eventId(), event.correlationId(), reason);
    }

    private record Pending(UUID id, UUID eventId, String type, String payload, String correlationId) { }
}
