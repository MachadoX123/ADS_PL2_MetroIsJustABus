package com.metroisjustabus.notifications.subscription;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record SubscriptionResponse(
    UUID id,
    UUID passengerId,
    TargetType targetType,
    UUID targetId,
    LocalDate occurrenceDate,
    boolean active,
    Instant createdAt
) {
    public static SubscriptionResponse from(Subscription s) {
        return new SubscriptionResponse(
            s.getId(), s.getPassengerId(), s.getTargetType(),
            s.getTargetId(), s.getOccurrenceDate(), s.isActive(), s.getCreatedAt());
    }
}
