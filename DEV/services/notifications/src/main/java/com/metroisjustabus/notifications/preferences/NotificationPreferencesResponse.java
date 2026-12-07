package com.metroisjustabus.notifications.preferences;

import java.util.List;
import java.util.UUID;

public record NotificationPreferencesResponse(
    UUID passengerId,
    List<String> channels,
    List<String> eventTypes
) {
    public static NotificationPreferencesResponse from(NotificationPreference p) {
        return new NotificationPreferencesResponse(p.getPassengerId(), p.getChannels(), p.getEventTypes());
    }
}
