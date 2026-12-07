package com.metroisjustabus.notifications.preferences;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationPreferenceService {

    private static final List<String> DEFAULT_CHANNELS = List.of("IN_APP");
    private static final List<String> DEFAULT_EVENT_TYPES = List.of(
        "DISRUPTION_CREATED", "DISRUPTION_UPDATED", "DISRUPTION_RESOLVED",
        "SCHEDULE_CHANGED", "OCCUPANCY_ALERT");

    private final NotificationPreferenceRepository repository;

    public NotificationPreferenceService(NotificationPreferenceRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public NotificationPreferencesResponse getPreferences(UUID passengerId) {
        return repository.findByPassengerId(passengerId)
            .map(NotificationPreferencesResponse::from)
            .orElse(new NotificationPreferencesResponse(passengerId, DEFAULT_CHANNELS, DEFAULT_EVENT_TYPES));
    }

    @Transactional
    public NotificationPreferencesResponse updatePreferences(UUID passengerId, UpdatePreferencesRequest request) {
        NotificationPreference pref = repository.findByPassengerId(passengerId)
            .orElse(new NotificationPreference(passengerId, request.channels(), request.eventTypes()));
        // IN_APP is mandatory (RF-045 / AS-14) — always enforce it in channels
        List<String> channels = new java.util.ArrayList<>(request.channels());
        if (!channels.contains("IN_APP")) {
            channels.add("IN_APP");
        }
        pref.setChannels(channels);
        pref.setEventTypes(request.eventTypes());
        return NotificationPreferencesResponse.from(repository.save(pref));
    }

    @Transactional(readOnly = true)
    public boolean isEventTypeEnabled(UUID passengerId, String eventType) {
        return repository.findByPassengerId(passengerId)
            .map(p -> p.getEventTypes().contains(eventType))
            .orElse(true);
    }

    @Transactional(readOnly = true)
    public boolean isChannelEnabled(UUID passengerId, String channel) {
        // IN_APP is always enabled (mandatory channel per RF-045 / AS-14)
        if ("IN_APP".equals(channel)) {
            return true;
        }
        return repository.findByPassengerId(passengerId)
            .map(p -> p.getChannels().contains(channel))
            .orElse(false);
    }
}
