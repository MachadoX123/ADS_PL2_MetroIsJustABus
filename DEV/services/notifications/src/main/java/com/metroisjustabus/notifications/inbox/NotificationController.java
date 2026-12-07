package com.metroisjustabus.notifications.inbox;

import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/notifications")
@PreAuthorize("hasRole('PASSENGER')")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public ResponseEntity<List<NotificationResponse>> listNotifications(
            @AuthenticationPrincipal String passengerIdStr,
            @RequestParam(required = false, defaultValue = "false") boolean unread) {
        UUID passengerId = UUID.fromString(passengerIdStr);
        return ResponseEntity.ok(notificationService.listNotifications(passengerId, unread));
    }

    @PostMapping("/{id}/read")
    public ResponseEntity<NotificationResponse> markAsRead(
            @PathVariable UUID id,
            @AuthenticationPrincipal String passengerIdStr) {
        UUID passengerId = UUID.fromString(passengerIdStr);
        return ResponseEntity.ok(notificationService.markAsRead(passengerId, id));
    }
}
