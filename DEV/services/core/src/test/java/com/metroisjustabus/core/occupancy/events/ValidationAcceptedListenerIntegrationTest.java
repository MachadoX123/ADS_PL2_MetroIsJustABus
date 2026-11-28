package com.metroisjustabus.core.occupancy.events;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.metroisjustabus.core.domain.TripOccurrence;
import com.metroisjustabus.core.service.TripOccupancyService;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.listener.MessageListenerContainer;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.dao.TransientDataAccessResourceException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static com.metroisjustabus.core.occupancy.events.OccupancyMessagingConfiguration.ACCEPTED;
import static com.metroisjustabus.core.occupancy.events.OccupancyMessagingConfiguration.DLQ;
import static com.metroisjustabus.core.occupancy.events.OccupancyMessagingConfiguration.EXCHANGE;
import static com.metroisjustabus.core.occupancy.events.OccupancyMessagingConfiguration.LISTENER;
import static com.metroisjustabus.core.occupancy.events.OccupancyMessagingConfiguration.QUEUE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@Testcontainers
@SpringBootTest(properties = "core.occupancy.events.enabled=true")
class ValidationAcceptedListenerIntegrationTest {

    private static final UUID SCHEDULE_ID = UUID.fromString("770e8400-e29b-41d4-a716-446655440000");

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

    @Autowired private JdbcTemplate jdbc;
    @Autowired private RabbitTemplate rabbit;
    @Autowired private ObjectMapper json;
    @Autowired private AmqpAdmin admin;
    @Autowired private RabbitListenerEndpointRegistry listeners;
    @SpyBean private TripOccupancyService occupancy;

    @Test
    void consume_distinctValidationsAndDuplicate_countsEachValidationOnce() throws Exception {
        TripOccurrence occurrence = occurrence();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        send(event(1, first, occurrence.id()));
        waitForOccupancy(occurrence, 1);
        send(event(1, first, occurrence.id()));
        send(event(1, second, occurrence.id()));
        waitForOccupancy(occurrence, 2);

        verify(occupancy, times(2)).recordAcceptedValidation(occurrence.id(), first);
    }

    @Test
    void consume_whenOccurrenceBecomesFull_recordsFurtherDistinctValidations() throws Exception {
        TripOccurrence occurrence = occurrence(1);
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        assertThat(occupancy.getOccupancyStatus(occurrence.id()).full()).isFalse();

        send(event(1, first, occurrence.id()));
        waitForOccupancy(occurrence, 1);
        assertThat(occupancy.getOccupancyStatus(occurrence.id()).full()).isTrue();

        send(event(1, first, occurrence.id()));
        send(event(1, second, occurrence.id()));
        waitForOccupancy(occurrence, 2);
        verify(occupancy, times(2)).recordAcceptedValidation(occurrence.id(), first);
        assertThat(occupancy.getOccupancyStatus(occurrence.id()).occupancy()).isEqualTo(2);
        assertThat(occupancy.getOccupancyStatus(occurrence.id()).full()).isTrue();
    }

    @Test
    void consume_transientFailure_retriesAndCommits() throws Exception {
        TripOccurrence occurrence = occurrence();
        UUID id = UUID.randomUUID();
        doThrow(new TransientDataAccessResourceException("database temporarily unavailable"))
                .doCallRealMethod().when(occupancy).recordAcceptedValidation(occurrence.id(), id);

        send(event(1, id, occurrence.id()));
        waitForOccupancy(occurrence, 1);
        verify(occupancy, times(2)).recordAcceptedValidation(occurrence.id(), id);
    }

    @Test
    void consume_persistentFailure_deadLettersAndAcceptsReplayAfterRecovery() throws Exception {
        TripOccurrence occurrence = occurrence();
        UUID id = UUID.randomUUID();
        doThrow(new TransientDataAccessResourceException("database temporarily unavailable"))
                .when(occupancy).recordAcceptedValidation(occurrence.id(), id);

        send(event(1, id, occurrence.id()));
        Message dead = deadLetter(id);
        verify(occupancy, times(3)).recordAcceptedValidation(occurrence.id(), id);
        assertThat(occupancy.getOccupancy(occurrence.id())).isZero();

        org.mockito.Mockito.doCallRealMethod().when(occupancy).recordAcceptedValidation(occurrence.id(), id);
        send(dead);
        waitForOccupancy(occurrence, 1);
    }

    @Test
    void consume_malformedUnsupportedOrConflictingEvents_deadLettersWithoutCounting() throws Exception {
        TripOccurrence occurrence = occurrence();
        UUID wrongVersion = UUID.randomUUID();
        send(event(2, wrongVersion, occurrence.id()));
        deadLetter(wrongVersion);

        UUID fractionalVersion = UUID.randomUUID();
        send(event(1.5, fractionalVersion, occurrence.id()));
        deadLetter(fractionalVersion);

        UUID malformed = UUID.randomUUID();
        send(new Message(new byte[]{'{', 'x'}, properties(malformed)));
        deadLetter(malformed);

        UUID unknown = UUID.randomUUID();
        send(event(1, unknown, UUID.randomUUID()));
        deadLetter(unknown);

        TripOccurrence original = occurrence();
        UUID conflict = UUID.randomUUID();
        occupancy.recordAcceptedValidation(original.id(), conflict);
        send(event(1, conflict, occurrence.id()));
        deadLetter(conflict);
        verify(occupancy, times(1)).recordAcceptedValidation(occurrence.id(), conflict);
        verify(occupancy, times(0)).recordAcceptedValidation(occurrence.id(), malformed);
        verify(occupancy, times(0)).recordAcceptedValidation(occurrence.id(), wrongVersion);
        verify(occupancy, times(0)).recordAcceptedValidation(occurrence.id(), fractionalVersion);

        assertThat(occupancy.getOccupancy(occurrence.id())).isZero();
        assertThat(occupancy.getOccupancy(original.id())).isEqualTo(1);
    }

    @Test
    void consume_listenerUnavailable_keepsEventUntilListenerRestarts() throws Exception {
        TripOccurrence occurrence = occurrence();
        MessageListenerContainer listener = listeners.getListenerContainer(LISTENER);
        assertThat(listener).isNotNull();
        listener.stop();
        try {
            send(event(1, UUID.randomUUID(), occurrence.id()));
            await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                    assertThat(admin.getQueueInfo(QUEUE).getMessageCount()).isEqualTo(1));
            assertThat(occupancy.getOccupancy(occurrence.id())).isZero();
        } finally {
            listener.start();
        }
        waitForOccupancy(occurrence, 1);
    }

    private TripOccurrence occurrence() {
        return occurrence(0);
    }

    private TripOccurrence occurrence(int capacity) {
        UUID trip = UUID.randomUUID();
        jdbc.update("INSERT INTO planned_trips (id, schedule_id, trip_number, capacity) VALUES (?, ?, ?, ?)",
                trip, SCHEDULE_ID, trip.toString(), capacity);
        return occupancy.resolveOrCreateOccurrence(trip, LocalDate.of(2026, 11, 30));
    }

    private Message event(Number version, UUID validation, UUID occurrence) throws Exception {
        return new Message(json.writeValueAsBytes(Map.of(
                "schemaVersion", version, "validationId", validation, "occurrenceId", occurrence)),
                properties(validation));
    }

    private static MessageProperties properties(UUID validation) {
        MessageProperties properties = new MessageProperties();
        properties.setMessageId(validation.toString());
        properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        properties.setHeader("X-Correlation-ID", "rf035-test");
        return properties;
    }

    private void send(Message message) {
        rabbit.send(EXCHANGE, ACCEPTED, message);
    }

    private Message deadLetter(UUID validation) {
        Message dead = rabbit.receive(DLQ, 10_000);
        assertThat(dead).isNotNull();
        assertThat(dead.getMessageProperties().getMessageId()).isEqualTo(validation.toString());
        assertThat(dead.getMessageProperties().getHeader("X-Correlation-ID").toString()).isEqualTo("rf035-test");
        return dead;
    }

    private void waitForOccupancy(TripOccurrence occurrence, long expected) {
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                assertThat(occupancy.getOccupancy(occurrence.id())).isEqualTo(expected));
    }
}
