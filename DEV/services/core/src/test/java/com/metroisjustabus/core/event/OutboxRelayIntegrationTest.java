package com.metroisjustabus.core.event;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(properties = "core.outbox.relay.enabled=false")
@Testcontainers
class OutboxRelayIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> DATABASE = new PostgreSQLContainer<>("postgres:16-alpine");

    @Container
    static final RabbitMQContainer BROKER = new RabbitMQContainer("rabbitmq:4-management-alpine")
            .withAdminUser("mjb-test")
            .withAdminPassword("mjb-test-password");

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DATABASE::getJdbcUrl);
        registry.add("spring.datasource.username", DATABASE::getUsername);
        registry.add("spring.datasource.password", DATABASE::getPassword);
        registry.add("spring.rabbitmq.host", BROKER::getHost);
        registry.add("spring.rabbitmq.port", BROKER::getAmqpPort);
        registry.add("spring.rabbitmq.username", BROKER::getAdminUsername);
        registry.add("spring.rabbitmq.password", BROKER::getAdminPassword);
    }

    @Autowired private JdbcTemplate jdbc;
    @Autowired private RabbitTemplate rabbit;
    @Autowired private AmqpAdmin admin;
    @Autowired private PlatformTransactionManager transactions;
    @Autowired private ObjectMapper json;

    @Test
    void publishPendingEvents_unroutableThenRouted_confirmsCommittedEventWithStableHeaders() throws Exception {
        UUID eventId = UUID.randomUUID();
        String payload = json.writeValueAsString(Map.of("eventId", eventId, "correlationId", "rf053-relay"));
        var relay = new OutboxRelay(jdbc, rabbit, transactions);
        admin.declareExchange(new org.springframework.amqp.core.TopicExchange(RabbitMQConfig.EXCHANGE, true, false));

        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            jdbc.update("INSERT INTO event_outbox(event_id, event_type, payload) VALUES (?, ?, ?::jsonb)",
                    eventId, "SCHEDULE_CHANGED", payload);
            relay.publishPendingEvents();
            assertThat(isPublished(eventId)).isFalse();
        });

        relay.publishPendingEvents();
        assertThat(isPublished(eventId)).isFalse();

        String queue = "rf053-relay-test";
        admin.declareQueue(new Queue(queue));
        admin.declareBinding(new Binding(queue, Binding.DestinationType.QUEUE,
                RabbitMQConfig.EXCHANGE, "schedule.changed", Map.of()));

        relay.publishPendingEvents();
        relay.publishPendingEvents();
        assertThat(isPublished(eventId)).isTrue();
        var message = rabbit.receive(queue, 5_000);
        assertThat(message).isNotNull();
        assertThat(json.readTree(message.getBody()).path("eventId").asText()).isEqualTo(eventId.toString());
        assertThat(message.getMessageProperties().getMessageId()).isEqualTo(eventId.toString());
        assertThat(message.getMessageProperties().<String>getHeader("X-Correlation-ID")).isEqualTo("rf053-relay");
        assertThat(message.getMessageProperties().getReceivedDeliveryMode()).isEqualTo(MessageDeliveryMode.PERSISTENT);
        assertThat(rabbit.receive(queue)).isNull();
    }

    private boolean isPublished(UUID eventId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT published FROM event_outbox WHERE event_id = ?", Boolean.class, eventId));
    }
}
