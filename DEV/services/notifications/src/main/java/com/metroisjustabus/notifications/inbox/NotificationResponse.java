package com.metroisjustabus.notifications.inbox;

import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(
    UUID id,
    UUID eventId,
    String eventType,
    String channel,
    String title,
    String body,
    Instant readAt,
    Instant createdAt
) {
    public static NotificationResponse from(Notification n) {
        return new NotificationResponse(
            n.getId(), n.getEventId(), n.getEventType(), n.getChannel(),
            n.getTitle(), n.getBody(), n.getReadAt(), n.getCreatedAt());
    }
}
