package com.metroisjustabus.core.internal;

import com.metroisjustabus.core.domain.LineRepository;
import com.metroisjustabus.core.domain.PlannedTripRepository;
import com.metroisjustabus.core.domain.StopRepository;
import com.metroisjustabus.core.domain.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Internal service-to-service API for the Notifications service.
 * Secured by a shared X-Service-Secret header (private Docker network only).
 */
@RestController
@RequestMapping("/api/v1/internal")
public class InternalApiController {

    private final String serviceSecret;
    private final UserRepository userRepository;
    private final LineRepository lineRepository;
    private final StopRepository stopRepository;
    private final PlannedTripRepository plannedTripRepository;

    public InternalApiController(
            @Value("${core.service-secret:mjb-service-secret}") String serviceSecret,
            UserRepository userRepository,
            LineRepository lineRepository,
            StopRepository stopRepository,
            PlannedTripRepository plannedTripRepository) {
        this.serviceSecret = serviceSecret;
        this.userRepository = userRepository;
        this.lineRepository = lineRepository;
        this.stopRepository = stopRepository;
        this.plannedTripRepository = plannedTripRepository;
    }

    @GetMapping("/users/{id}/email")
    public ResponseEntity<?> userEmail(@PathVariable UUID id, HttpServletRequest request) {
        if (!authorized(request)) {
            return ResponseEntity.status(401).body(Map.of("error", Map.of("code", "UNAUTHORIZED", "message", "Invalid service secret")));
        }
        return userRepository.findById(id)
            .<ResponseEntity<?>>map(u -> ResponseEntity.ok(Map.of("email", u.getEmail())))
            .orElseGet(() -> ResponseEntity.status(404).body(Map.of("error", Map.of("code", "USER_NOT_FOUND", "message", "User not found"))));
    }

    @GetMapping("/users/{id}/token-version")
    public ResponseEntity<?> userTokenVersion(@PathVariable UUID id, HttpServletRequest request) {
        if (!authorized(request)) {
            return ResponseEntity.status(401).body(Map.of("error", Map.of("code", "UNAUTHORIZED", "message", "Invalid service secret")));
        }
        return userRepository.findById(id)
            .<ResponseEntity<?>>map(u -> ResponseEntity.ok(Map.of("tokenVersion", u.getTokenVersion())))
            .orElseGet(() -> ResponseEntity.status(404).body(Map.of("error", Map.of("code", "USER_NOT_FOUND", "message", "User not found"))));
    }

    @GetMapping("/targets/exists")
    public ResponseEntity<?> targetExists(@RequestParam String type, @RequestParam UUID id, HttpServletRequest request) {
        if (!authorized(request)) {
            return ResponseEntity.status(401).body(Map.of("error", Map.of("code", "UNAUTHORIZED", "message", "Invalid service secret")));
        }
        boolean exists = switch (type.toUpperCase()) {
            case "LINE" -> lineRepository.existsById(id);
            case "STOP" -> stopRepository.existsById(id);
            case "TRIP", "OCCURRENCE" -> plannedTripRepository.existsById(id);
            default -> false;
        };
        if (!exists) {
            return ResponseEntity.status(404).body(Map.of("error", Map.of("code", "TARGET_NOT_FOUND", "message", "Target not found")));
        }
        return ResponseEntity.ok(Map.of("exists", true));
    }

    private boolean authorized(HttpServletRequest request) {
        String header = request.getHeader("X-Service-Secret");
        return serviceSecret != null && serviceSecret.equals(header);
    }
}
