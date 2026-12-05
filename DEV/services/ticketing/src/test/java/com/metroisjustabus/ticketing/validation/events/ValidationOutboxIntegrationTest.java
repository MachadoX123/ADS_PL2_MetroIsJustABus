package com.metroisjustabus.ticketing.validation.events;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

@Testcontainers
@SpringBootTest
class ValidationOutboxIntegrationTest {

    private static final String FIXTURE_QUEUE = "rf035.publisher.fixture";

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Container
    static final RabbitMQContainer BROKER = new RabbitMQContainer("rabbitmq:4-management-alpine")
            .withAdminUser("mjb-test")
            .withAdminPassword("mjb-test-password");

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.rabbitmq.host", BROKER::getHost);
        registry.add("spring.rabbitmq.port", BROKER::getAmqpPort);
        registry.add("spring.rabbitmq.username", BROKER::getAdminUsername);
        registry.add("spring.rabbitmq.password", BROKER::getAdminPassword);
    }

    @Autowired private ValidationEventOutbox outbox;
    @Autowired private ValidationOutboxPublisher publisher;
    @Autowired private PlatformTransactionManager manager;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private RabbitTemplate rabbit;
    @Autowired private AmqpAdmin admin;
    @Autowired private ObjectMapper json;

    @BeforeEach
    void isolateScenario() {
        jdbc.update("DELETE FROM validation_event_outbox");
        admin.deleteQueue(FIXTURE_QUEUE);
        admin.declareExchange(new TopicExchange(ValidationOutboxPublisher.EXCHANGE));
    }

    @Test
    void stageAcceptedValidation_callerRollsBackOrIsMissingTransaction_preservesAtomicity() {
        UUID validation = UUID.randomUUID();
        UUID occurrence = UUID.randomUUID();
        assertThatThrownBy(() -> outbox.stageAcceptedValidation(validation, occurrence, null))
                .isInstanceOf(IllegalTransactionStateException.class);

        new TransactionTemplate(manager).executeWithoutResult(status -> {
            assertThat(outbox.stageAcceptedValidation(validation, occurrence, null)).isTrue();
            status.setRollbackOnly();
        });

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM validation_event_outbox", Long.class)).isZero();
    }

    @Test
    void stageAcceptedValidation_repetitionOrDifferentOccurrence_keepsFirstEvent() {
        UUID validation = UUID.randomUUID();
        UUID occurrence = UUID.randomUUID();
        assertThat(stage(validation, occurrence)).isTrue();
        assertThat(stage(validation, occurrence)).isFalse();
        assertThatThrownBy(() -> stage(validation, UUID.randomUUID())).isInstanceOf(IllegalStateException.class);

        assertThat(jdbc.queryForObject("SELECT occurrence_id FROM validation_event_outbox WHERE id = ?",
                UUID.class, validation)).isEqualTo(occurrence);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM validation_event_outbox", Long.class)).isEqualTo(1);
    }

    @Test
    void publishPending_unroutableMessage_retainsItUntilRoutedAndConfirmed() throws Exception {
        UUID validation = UUID.randomUUID();
        UUID occurrence = UUID.randomUUID();
        stage(validation, occurrence);
        publisher.publishPending();

        assertThat(isPublished(validation)).isFalse();
        assertThat(jdbc.queryForObject("""
                SELECT next_attempt_at > CURRENT_TIMESTAMP FROM validation_event_outbox WHERE id = ?
                """, Boolean.class, validation)).isTrue();

        bindFixtureQueue();
        jdbc.update("UPDATE validation_event_outbox SET next_attempt_at = CURRENT_TIMESTAMP WHERE id = ?", validation);
        publisher.publishPending();
        assertThat(isPublished(validation)).isTrue();
        verifyMessage(validation, occurrence);
    }

    @Test
    void publishPending_brokerUnavailable_deliversAfterRecovery() throws Exception {
        bindFixtureQueue();
        UUID validation = UUID.randomUUID();
        UUID occurrence = UUID.randomUUID();
        stage(validation, occurrence);

        assertThat(BROKER.execInContainer("rabbitmqctl", "stop_app").getExitCode()).isZero();
        try {
            publisher.publishPending();
            assertThat(isPublished(validation)).isFalse();
        } finally {
            assertThat(BROKER.execInContainer("rabbitmqctl", "start_app").getExitCode()).isZero();
        }

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
            publisher.publishPending();
            assertThat(isPublished(validation)).isTrue();
        });
        verifyMessage(validation, occurrence);
    }

    private boolean stage(UUID validation, UUID occurrence) {
        return Boolean.TRUE.equals(new TransactionTemplate(manager)
                .execute(status -> outbox.stageAcceptedValidation(validation, occurrence, "rf035-fixture")));
    }

    private boolean isPublished(UUID validation) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT published_at IS NOT NULL FROM validation_event_outbox WHERE id = ?
                """, Boolean.class, validation));
    }

    private void bindFixtureQueue() {
        Queue queue = QueueBuilder.durable(FIXTURE_QUEUE).build();
        admin.declareQueue(queue);
        admin.declareBinding(BindingBuilder.bind(queue).to(new TopicExchange(ValidationOutboxPublisher.EXCHANGE))
                .with(ValidationOutboxPublisher.ACCEPTED));
    }

    private void verifyMessage(UUID validation, UUID occurrence) throws Exception {
        Message message = rabbit.receive(FIXTURE_QUEUE, 5_000);
        assertThat(message).isNotNull();
        assertThat(message.getMessageProperties().getMessageId()).isEqualTo(validation.toString());
        assertThat(message.getMessageProperties().getReceivedDeliveryMode()).isEqualTo(MessageDeliveryMode.PERSISTENT);
        assertThat(message.getMessageProperties().getHeader("X-Correlation-ID").toString()).isEqualTo("rf035-fixture");
        var payload = json.readTree(message.getBody());
        assertThat(payload.get("schemaVersion").intValue()).isEqualTo(1);
        assertThat(payload.get("validationId").asText()).isEqualTo(validation.toString());
        assertThat(payload.get("occurrenceId").asText()).isEqualTo(occurrence.toString());
    }
}
