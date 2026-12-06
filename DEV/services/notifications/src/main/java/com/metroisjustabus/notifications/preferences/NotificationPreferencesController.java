package com.metroisjustabus.notifications.preferences;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/notifications/preferences")
@PreAuthorize("hasRole('PASSENGER')")
public class NotificationPreferencesController {

    private final NotificationPreferenceService preferenceService;

    public NotificationPreferencesController(NotificationPreferenceService preferenceService) {
        this.preferenceService = preferenceService;
    }

    @GetMapping
    public ResponseEntity<NotificationPreferencesResponse> getPreferences(
            @AuthenticationPrincipal String passengerIdStr) {
        UUID passengerId = UUID.fromString(passengerIdStr);
        return ResponseEntity.ok(preferenceService.getPreferences(passengerId));
    }

    @PutMapping
    public ResponseEntity<NotificationPreferencesResponse> updatePreferences(
            @Valid @RequestBody UpdatePreferencesRequest request,
            @AuthenticationPrincipal String passengerIdStr) {
        UUID passengerId = UUID.fromString(passengerIdStr);
        return ResponseEntity.ok(preferenceService.updatePreferences(passengerId, request));
    }
}
