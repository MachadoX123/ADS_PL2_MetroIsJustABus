package com.metroisjustabus.notifications.subscription;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/subscriptions")
@PreAuthorize("hasRole('PASSENGER')")
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    public SubscriptionController(SubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    @PostMapping
    public ResponseEntity<SubscriptionResponse> createSubscription(
            @Valid @RequestBody CreateSubscriptionRequest request,
            @AuthenticationPrincipal String passengerIdStr) {
        UUID passengerId = UUID.fromString(passengerIdStr);
        SubscriptionResponse created = subscriptionService.createSubscription(passengerId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public ResponseEntity<List<SubscriptionResponse>> listSubscriptions(
            @AuthenticationPrincipal String passengerIdStr) {
        UUID passengerId = UUID.fromString(passengerIdStr);
        return ResponseEntity.ok(subscriptionService.listSubscriptions(passengerId));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> cancelSubscription(
            @PathVariable UUID id,
            @AuthenticationPrincipal String passengerIdStr) {
        UUID passengerId = UUID.fromString(passengerIdStr);
        subscriptionService.cancelSubscription(passengerId, id);
        return ResponseEntity.noContent().build();
    }
}
