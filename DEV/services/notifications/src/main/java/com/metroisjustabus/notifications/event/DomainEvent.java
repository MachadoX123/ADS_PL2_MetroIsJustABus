package com.metroisjustabus.notifications.event;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Domain event consumed from RabbitMQ. Published by Core (and optionally Ticketing).
 */
public record DomainEvent(
    UUID eventId,
    String eventType,
    Instant timestamp,
    String targetType,
    UUID targetId,
    UUID lineId,
    List<UUID> stopIds,
    UUID plannedTripId,
    String details
) { }
