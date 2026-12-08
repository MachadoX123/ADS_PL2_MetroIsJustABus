package com.metroisjustabus.notifications.inbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.metroisjustabus.notifications.coreclient.CoreClient;
import com.metroisjustabus.notifications.event.DeadLetterEntry;
import com.metroisjustabus.notifications.event.DeadLetterRepository;
import com.metroisjustabus.notifications.event.DomainEvent;
import com.metroisjustabus.notifications.event.NotificationDelivery;
import com.metroisjustabus.notifications.event.NotificationDeliveryRepository;
import com.metroisjustabus.notifications.event.NotificationMatchingEngine;
import com.metroisjustabus.notifications.preferences.NotificationPreferenceService;
import com.metroisjustabus.notifications.preferences.UpdatePreferencesRequest;
import com.metroisjustabus.notifications.subscription.CreateSubscriptionRequest;
import com.metroisjustabus.notifications.subscription.SubscriptionResponse;
import com.metroisjustabus.notifications.subscription.SubscriptionService;
import com.metroisjustabus.notifications.subscription.TargetType;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Integration tests verifying RF-055 notification, delivery, and DLQ history preservation
 * on real PostgreSQL 16 + Flyway V6.
 */
@Testcontainers
@SpringBootTest(properties = {
    "spring.rabbitmq.listener.simple.auto-startup=false",
    "jwt.secret=404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970"
})
class NotificationHistoryIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("notifications_db")
            .withUsername("mjb")
            .withPassword("mjb_test_password");

    @DynamicPropertySource
    static void registerPostgresProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private SubscriptionService subscriptionService;

    @Autowired
    private NotificationPreferenceService preferenceService;

    @Autowired
    private NotificationMatchingEngine matchingEngine;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationDeliveryRepository deliveryRepository;

    @Autowired
    private DeadLetterRepository deadLetterRepository;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Flyway flyway;

    @MockBean
    private CoreClient coreClient;

    @MockBean
    private JavaMailSender mailSender;

    @Test
    void cancelSubscriptionAndUpdatePreferences_afterNotificationSent_preservesNotificationAndDeliveryHistory() {
        UUID passengerId = UUID.randomUUID();
        UUID lineId = UUID.randomUUID();
        when(coreClient.targetExists(anyString(), org.mockito.ArgumentMatchers.eq(lineId))).thenReturn(true);

        SubscriptionResponse sub = subscriptionService.createSubscription(
                passengerId, new CreateSubscriptionRequest(TargetType.LINE, lineId, null));

        matchingEngine.processEvent(new DomainEvent(
                UUID.randomUUID(),
                "DISRUPTION_CREATED",
                Instant.now(),
                "LINE",
                lineId,
                lineId,
                List.of(),
                null,
                "Service delayed 15 minutes"));

        List<NotificationResponse> before = notificationService.listNotifications(passengerId, false);
        assertThat(before).hasSize(1);
        UUID notificationId = before.get(0).id();

        // Mark as read, cancel subscription, and change preferences.
        NotificationResponse read = notificationService.markAsRead(passengerId, notificationId);
        assertThat(read.readAt()).isNotNull();
        subscriptionService.cancelSubscription(passengerId, sub.id());
        preferenceService.updatePreferences(passengerId, new UpdatePreferencesRequest(
                List.of("IN_APP"), List.of("SCHEDULE_CHANGED")));

        // Historical notification and delivery remain preserved and readable.
        List<NotificationResponse> after = notificationService.listNotifications(passengerId, false);
        assertThat(after).hasSize(1);
        assertThat(after.get(0).id()).isEqualTo(notificationId);
        assertThat(after.get(0).body()).isEqualTo("Service delayed 15 minutes");
        assertThat(after.get(0).readAt()).isNotNull();

        List<NotificationDelivery> deliveries = deliveryRepository.findAll().stream()
                .filter(d -> notificationId.equals(d.getNotificationId()))
                .toList();
        assertThat(deliveries).hasSize(1);
        assertThat(deliveries.get(0).getStatus()).isEqualTo("SENT");
    }

    @Test
    void deleteOrMutateNotificationHistory_notificationsDeliveriesAndDlq_rejectsWithDataIntegrityViolation() {
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("6");

        UUID passengerId = UUID.randomUUID();
        Notification saved = notificationRepository.saveAndFlush(new Notification(
                passengerId, UUID.randomUUID(), "DISRUPTION_CREATED", "IN_APP",
                "Original title", "Original body"));
        NotificationDelivery delivery = new NotificationDelivery(saved.getId(), "IN_APP");
        delivery.setStatus("SENT");
        delivery.setAttempts(1);
        delivery = deliveryRepository.saveAndFlush(delivery);
        DeadLetterEntry dlq = deadLetterRepository.saveAndFlush(
                new DeadLetterEntry(saved.getId(), "EMAIL", "SMTP unavailable"));

        UUID notificationId = saved.getId();
        UUID deliveryId = delivery.getId();
        UUID dlqId = dlq.getId();

        assertThatThrownBy(() -> jdbc.update("DELETE FROM notifications WHERE id = ?", notificationId))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("DELETE FROM notification_deliveries WHERE id = ?", deliveryId))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("DELETE FROM dead_letter_queue WHERE id = ?", dlqId))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "UPDATE notifications SET body = 'Tampered body' WHERE id = ?", notificationId))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "UPDATE dead_letter_queue SET failure_reason = 'Tampered' WHERE id = ?", dlqId))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "UPDATE notification_deliveries SET notification_id = ? WHERE id = ?",
                UUID.randomUUID(), deliveryId))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "UPDATE notification_deliveries SET channel = 'EMAIL' WHERE id = ?", deliveryId))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Legitimate delivery retry status updates remain allowed.
        jdbc.update("UPDATE notification_deliveries SET attempts = 2 WHERE id = ?", deliveryId);
        assertThat(jdbc.queryForObject(
                "SELECT attempts FROM notification_deliveries WHERE id = ?", Integer.class, deliveryId))
                .isEqualTo(2);

        // Marking as read once is allowed; clearing or modifying read_at afterward is rejected.
        NotificationResponse marked = notificationService.markAsRead(passengerId, notificationId);
        assertThat(marked.readAt()).isNotNull();
        assertThat(marked.body()).isEqualTo("Original body");

        assertThatThrownBy(() -> jdbc.update(
                "UPDATE notifications SET read_at = NULL WHERE id = ?", notificationId))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "UPDATE notifications SET read_at = NOW() + INTERVAL '1 hour' WHERE id = ?", notificationId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
