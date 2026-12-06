package com.metroisjustabus.notifications.event;

import com.metroisjustabus.notifications.coreclient.CoreClient;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Dispatches notifications via IN_APP (already persisted by matching engine)
 * and EMAIL (SMTP via Mailpit). Implements at-least-once delivery with
 * up to maxRetries attempts, then moves to DLQ on permanent failure.
 */
@Service
public class NotificationDispatcher {

    private static final Logger log = LoggerFactory.getLogger(NotificationDispatcher.class);

    private final JavaMailSender mailSender;
    private final NotificationDeliveryRepository deliveryRepository;
    private final DeadLetterRepository deadLetterRepository;
    private final CoreClient coreClient;
    private final int maxRetries;
    private final String mailFrom;

    public NotificationDispatcher(
            JavaMailSender mailSender,
            NotificationDeliveryRepository deliveryRepository,
            DeadLetterRepository deadLetterRepository,
            CoreClient coreClient,
            @Value("${notifications.delivery.max-retries:3}") int maxRetries,
            @Value("${notifications.mail.from:noreply@metroisjustabus.pt}") String mailFrom) {
        this.mailSender = mailSender;
        this.deliveryRepository = deliveryRepository;
        this.deadLetterRepository = deadLetterRepository;
        this.coreClient = coreClient;
        this.maxRetries = maxRetries;
        this.mailFrom = mailFrom;
    }

    // Not @Transactional: the retry loop sleeps between attempts and must not hold a DB connection
    public void dispatchInApp(UUID notificationId, UUID passengerId, UUID eventId, String title, String body) {
        // IN_APP delivery is recorded as SENT immediately (the row already exists in notifications)
        NotificationDelivery delivery = new NotificationDelivery(notificationId, "IN_APP");
        delivery.setStatus("SENT");
        delivery.setAttempts(1);
        deliveryRepository.save(delivery);
        log.debug("IN_APP delivery recorded as SENT for notification {} (passenger {}, event {})",
            notificationId, passengerId, eventId);
    }

    // Not @Transactional: the retry loop sleeps between attempts and must not hold a DB connection
    public void dispatchEmail(UUID notificationId, UUID passengerId, UUID eventId, String title, String body) {
        // Resolve the passenger's registered email from Core; fall back to a simulated address
        String to = coreClient.resolveEmail(passengerId);
        if (to == null || to.isBlank()) {
            to = "passenger-" + passengerId + "@metroisjustabus.pt";
        }
        NotificationDelivery delivery = new NotificationDelivery(notificationId, "EMAIL");
        deliveryRepository.save(delivery);

        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            delivery.setAttempts(attempt);
            try {
                SimpleMailMessage message = new SimpleMailMessage();
                message.setFrom(mailFrom);
                message.setTo(to);
                message.setSubject(title);
                message.setText(body);
                mailSender.send(message);
                delivery.setStatus("SENT");
                deliveryRepository.save(delivery);
                log.info("EMAIL sent to {} for event {} on attempt {}", to, eventId, attempt);
                return;
            } catch (Exception e) {
                delivery.setLastError(e.getMessage());
                log.warn("EMAIL attempt {} failed for event {}: {}", attempt, eventId, e.getMessage());
                if (attempt < maxRetries) {
                    try {
                        // Backoff per design: 1s, 5s, 25s (5^(attempt-1))
                        Thread.sleep((long) Math.pow(5, attempt - 1) * 1000L);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }

        delivery.setStatus("DLQ");
        deliveryRepository.save(delivery);
        deadLetterRepository.save(new DeadLetterEntry(notificationId, "EMAIL",
            "Failed after " + maxRetries + " attempts: " + delivery.getLastError()));
        log.error("EMAIL moved to DLQ for notification {} (event {}) after {} attempts",
            notificationId, eventId, maxRetries);
    }
}
