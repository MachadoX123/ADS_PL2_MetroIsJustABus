package com.metroisjustabus.notifications.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import static org.mockito.Mockito.when;

import com.metroisjustabus.notifications.coreclient.CoreClient;
import com.metroisjustabus.notifications.inbox.Notification;
import com.metroisjustabus.notifications.inbox.NotificationRepository;
import com.metroisjustabus.notifications.preferences.NotificationPreferenceService;
import com.metroisjustabus.notifications.subscription.Subscription;
import com.metroisjustabus.notifications.subscription.SubscriptionRepository;
import com.metroisjustabus.notifications.subscription.TargetType;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * End-to-end flow test (event -> subscription match -> notification -> delivery)
 * against a real database. Regression test for the runtime FK violation on
 * notification_deliveries_notification_id_fkey, which only manifested with a
 * real EntityManagerFactory and was invisible to mocked unit tests.
 *
 * Traceability: RF-042, RF-043, RF-045, RF-047, RNF-005.
 */
@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:flow;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.flyway.enabled=false",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.rabbitmq.listener.simple.auto-startup=false",
    "jwt.secret=404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970"
})
class NotificationFlowIntegrationTest {

    @Autowired
    private NotificationMatchingEngine matchingEngine;

    @Autowired
    private SubscriptionRepository subscriptionRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationDeliveryRepository deliveryRepository;

    @MockBean
    private JavaMailSender mailSender;

    @MockBean
    private CoreClient coreClient;

    // Mocked because H2 cannot round-trip the JSONB-mapped preference columns;
    // the FK regression under test does not involve preferences.
    @MockBean
    private NotificationPreferenceService preferenceService;

    private List<NotificationDelivery> deliveriesFor(UUID passengerId) {
        List<UUID> notificationIds = notificationRepository
                .findByPassengerIdOrderByCreatedAtDesc(passengerId).stream()
                .map(Notification::getId)
                .toList();
        return deliveryRepository.findAll().stream()
                .filter(d -> notificationIds.contains(d.getNotificationId()))
                .toList();
    }

    @BeforeEach
    void defaultPreferences() {
        // Default (no preference row): all event types enabled, IN_APP only — mirror
        // NotificationPreferenceService defaults, since the service is mocked here.
        when(preferenceService.isEventTypeEnabled(
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyString())).thenReturn(true);
        when(preferenceService.isChannelEnabled(
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq("IN_APP"))).thenReturn(true);
        when(preferenceService.isChannelEnabled(
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq("EMAIL"))).thenReturn(false);
    }

    private DomainEvent lineEvent(UUID eventId, UUID lineId) {
        return new DomainEvent(eventId, "DISRUPTION_CREATED", Instant.now(),
                "LINE", lineId, lineId, List.of(), null, "Heavy traffic on the line");
    }

    @Test
    @DisplayName("event on subscribed line persists notification and SENT delivery rows (FK-safe)")
    void processEvent_persistsNotificationAndDelivery() {
        UUID passengerId = UUID.randomUUID();
        UUID lineId = UUID.randomUUID();
        subscriptionRepository.save(new Subscription(passengerId, TargetType.LINE, lineId, null));

        matchingEngine.processEvent(lineEvent(UUID.randomUUID(), lineId));

        List<Notification> notifications = notificationRepository.findByPassengerIdOrderByCreatedAtDesc(passengerId);
        assertThat(notifications).hasSize(1);
        assertThat(notifications.get(0).getChannel()).isEqualTo("IN_APP");

        List<NotificationDelivery> deliveries = deliveriesFor(passengerId);
        assertThat(deliveries).hasSize(1);
        assertThat(deliveries.get(0).getStatus()).isEqualTo("SENT");
        assertThat(deliveries.get(0).getChannel()).isEqualTo("IN_APP");
    }

    @Test
    @DisplayName("redelivered event is deduped: no duplicate notification or delivery rows")
    void processEvent_duplicateEvent_deduped() {
        UUID passengerId = UUID.randomUUID();
        UUID lineId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        subscriptionRepository.save(new Subscription(passengerId, TargetType.LINE, lineId, null));

        matchingEngine.processEvent(lineEvent(eventId, lineId));
        matchingEngine.processEvent(lineEvent(eventId, lineId));

        assertThat(notificationRepository.findByPassengerIdOrderByCreatedAtDesc(passengerId)).hasSize(1);
        assertThat(deliveriesFor(passengerId)).hasSize(1);
    }

    @Test
    @DisplayName("EMAIL-enabled passenger gets an email delivery via SMTP (RF-045)")
    void processEvent_emailEnabled_sendsEmailAndRecordsDelivery() {
        UUID passengerId = UUID.randomUUID();
        UUID lineId = UUID.randomUUID();
        subscriptionRepository.save(new Subscription(passengerId, TargetType.LINE, lineId, null));
        when(preferenceService.isEventTypeEnabled(org.mockito.ArgumentMatchers.eq(passengerId),
                org.mockito.ArgumentMatchers.anyString())).thenReturn(true);
        when(preferenceService.isChannelEnabled(passengerId, "EMAIL")).thenReturn(true);
        when(coreClient.resolveEmail(passengerId)).thenReturn("passenger@example.pt");

        matchingEngine.processEvent(lineEvent(UUID.randomUUID(), lineId));

        verify(mailSender).send(org.mockito.ArgumentMatchers.any(SimpleMailMessage.class));
        List<Notification> notifications = notificationRepository.findByPassengerIdOrderByCreatedAtDesc(passengerId);
        assertThat(notifications).hasSize(2);
        assertThat(notifications.stream().map(Notification::getChannel))
                .containsExactlyInAnyOrder("IN_APP", "EMAIL");
        // Regression: the inbox (IN_APP channel) must show exactly one item even when EMAIL
        // is also active — the EMAIL row is a delivery record, not an inbox entry.
        assertThat(notificationRepository
                .findByPassengerIdAndChannelOrderByCreatedAtDesc(passengerId, "IN_APP")).hasSize(1);
        assertThat(notificationRepository
                .findUnreadByPassengerIdAndChannel(passengerId, "IN_APP")).hasSize(1);
        List<NotificationDelivery> deliveries = deliveriesFor(passengerId);
        assertThat(deliveries).hasSize(2);
        assertThat(deliveries.stream().map(NotificationDelivery::getStatus)).containsOnly("SENT");
    }
}
