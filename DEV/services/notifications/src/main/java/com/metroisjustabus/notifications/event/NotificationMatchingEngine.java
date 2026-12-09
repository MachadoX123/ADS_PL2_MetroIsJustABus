package com.metroisjustabus.notifications.event;

import com.metroisjustabus.notifications.inbox.Notification;
import com.metroisjustabus.notifications.inbox.NotificationRepository;
import com.metroisjustabus.notifications.preferences.NotificationPreferenceService;
import com.metroisjustabus.notifications.subscription.Subscription;
import com.metroisjustabus.notifications.subscription.SubscriptionRepository;
import com.metroisjustabus.notifications.subscription.TargetType;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Matches domain events against active subscriptions, filters by passenger preferences,
 * and creates notifications with dedup on (eventId, passengerId, channel).
 */
@Service
public class NotificationMatchingEngine {

    private static final Logger log = LoggerFactory.getLogger(NotificationMatchingEngine.class);

    private final SubscriptionRepository subscriptionRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationPreferenceService preferenceService;
    private final NotificationDispatcher dispatcher;

    public NotificationMatchingEngine(
            SubscriptionRepository subscriptionRepository,
            NotificationRepository notificationRepository,
            NotificationPreferenceService preferenceService,
            NotificationDispatcher dispatcher) {
        this.subscriptionRepository = subscriptionRepository;
        this.notificationRepository = notificationRepository;
        this.preferenceService = preferenceService;
        this.dispatcher = dispatcher;
    }

    @Transactional
    public void processEvent(DomainEvent event) {
        List<UUID> lineIds = event.hasPublishedTargets() ? event.lineIds()
                : singleTarget(event.lineId(), "LINE".equals(event.targetType()), event.targetId());
        List<UUID> stopIds = event.stopIds() != null ? event.stopIds()
                : singleTarget(null, "STOP".equals(event.targetType()), event.targetId());
        List<UUID> tripIds = event.hasPublishedTargets() ? event.plannedTripIds()
                : singleTarget(event.plannedTripId(), "TRIP".equals(event.targetType())
                    || "TRIPS".equals(event.targetType()) || "OCCURRENCE".equals(event.targetType()), event.targetId());

        List<Subscription> matches = subscriptionRepository.findMatchingSubscriptions(lineIds, stopIds, tripIds);

        Set<UUID> notified = new HashSet<>();
        for (Subscription sub : matches) {
            if (!matchesSubscriptionAtEventTime(event, sub) || !notified.add(sub.getPassengerId())) {
                continue;
            }
            if (!preferenceService.isEventTypeEnabled(sub.getPassengerId(), event.eventType())) {
                continue;
            }
            String title = eventTitle(event);
            String body = event.details() != null ? event.details() : event.eventType();

            // IN_APP channel — always delivered (mandatory per RF-045 / AS-14)
            Notification inApp = createNotification(sub.getPassengerId(), event, "IN_APP", title, body);
            if (inApp != null) {
                dispatcher.dispatchInApp(inApp.getId(), sub.getPassengerId(), event.eventId(), title, body);
            }
            // EMAIL channel — only if passenger has opted in
            if (preferenceService.isChannelEnabled(sub.getPassengerId(), "EMAIL")) {
                Notification email = createNotification(sub.getPassengerId(), event, "EMAIL", title, body);
                if (email != null) {
                    dispatcher.dispatchEmail(email.getId(), sub.getPassengerId(), event.eventId(), title, body);
                }
            }
        }
    }

    private static List<UUID> singleTarget(UUID explicitId, boolean useTargetId, UUID targetId) {
        UUID id = explicitId != null ? explicitId : useTargetId ? targetId : null;
        return id == null ? List.of() : List.of(id);
    }

    private static boolean matchesSubscriptionAtEventTime(DomainEvent event, Subscription subscription) {
        if (!event.hasPublishedTargets()) {
            return true;
        }
        if (subscription.getCreatedAt().isAfter(event.timestamp())) {
            return false;
        }
        if (subscription.getTargetType() != TargetType.OCCURRENCE) {
            return true;
        }
        var date = subscription.getOccurrenceDate();
        return date != null && event.occurrenceImpact().stream()
                .anyMatch(affected -> affected.includes(subscription.getTargetId(), date));
    }

    private Notification createNotification(UUID passengerId, DomainEvent event, String channel,
                                       String title, String body) {
        // Pre-check dedup on (eventId, passengerId, channel). The unique index stays as a
        // DB backstop: if it ever fires, the transaction rolls back before any delivery row
        // is written, and the redelivered event is suppressed here by the pre-check.
        // (Catching the constraint violation mid-session and continuing corrupts the
        // Hibernate session and produced FK violations on notification_deliveries.)
        if (notificationRepository.existsByEventIdAndPassengerIdAndChannel(
                event.eventId(), passengerId, channel)) {
            log.debug("Duplicate notification suppressed for event {} passenger {} channel {}",
                event.eventId(), passengerId, channel);
            return null;
        }
        Notification notification = new Notification(
            passengerId, event.eventId(), event.eventType(), channel, title, body);
        // saveAndFlush guarantees the notifications row is in the DB (within this tx)
        // before the dispatcher records the delivery row referencing it.
        return notificationRepository.saveAndFlush(notification);
    }

    private String eventTitle(DomainEvent event) {
        return switch (event.eventType()) {
            case "DISRUPTION_CREATED" -> "New disruption on your subscribed route";
            case "DISRUPTION_UPDATED" -> "Disruption update on your subscribed route";
            case "DISRUPTION_RESOLVED" -> "Disruption resolved on your subscribed route";
            case "SCHEDULE_CHANGED" -> "Schedule change on your subscribed trip";
            case "OCCUPANCY_ALERT" -> occupancyAlertTitle(event.details());
            default -> "Notification: " + event.eventType();
        };
    }

    private String occupancyAlertTitle(String details) {
        if (details != null && details.toUpperCase().contains("FULL")) {
            return "Trip full on your subscribed route";
        }
        return "High occupancy on your subscribed trip";
    }
}
