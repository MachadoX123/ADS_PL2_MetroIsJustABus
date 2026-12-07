package com.metroisjustabus.notifications.coreclient;

import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Client for Core's internal service-to-service API (X-Service-Secret).
 * Used to validate subscription targets (422 INVALID_TARGET) and to resolve
 * the passenger's registered email address for EMAIL delivery.
 */
@Component
public class CoreClient {

    private static final Logger log = LoggerFactory.getLogger(CoreClient.class);

    private final RestClient restClient;

    public CoreClient(
            @Value("${core.base-url:http://localhost:8080}") String coreBaseUrl,
            @Value("${core.service-secret:mjb-service-secret}") String serviceSecret) {
        this.restClient = RestClient.builder()
            .baseUrl(coreBaseUrl)
            .defaultHeader("X-Service-Secret", serviceSecret)
            .build();
    }

    /** Returns true if the target (LINE/STOP/TRIP/OCCURRENCE) exists in Core. */
    public boolean targetExists(String targetType, UUID targetId) {
        try {
            var response = restClient.get()
                .uri(uriBuilder -> uriBuilder
                    .path("/api/v1/internal/targets/exists")
                    .queryParam("type", targetType)
                    .queryParam("id", targetId)
                    .build())
                .retrieve()
                .toBodilessEntity();
            return response.getStatusCode().is2xxSuccessful();
        } catch (Exception e) {
            log.warn("Target validation call to Core failed for {} {}: {}", targetType, targetId, e.getMessage());
            // Fail-open on Core unavailability so subscriptions are not blocked by Core outage (RNF-004 isolation)
            return true;
        }
    }

    /**
     * Resolves the user's current token version (ver claim baseline) from Core.
     * Returns null if Core is unavailable (callers should fail open, RNF-004).
     */
    public Integer resolveTokenVersion(UUID userId) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Integer> body = restClient.get()
                .uri("/api/v1/internal/users/{id}/token-version", userId)
                .retrieve()
                .body(Map.class);
            return body != null ? body.get("tokenVersion") : null;
        } catch (Exception e) {
            log.warn("Token version lookup for user {} failed: {}", userId, e.getMessage());
            return null;
        }
    }

    /** Resolves the passenger's registered email from Core. Returns null if unavailable. */
    public String resolveEmail(UUID passengerId) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, String> body = restClient.get()
                .uri("/api/v1/internal/users/{id}/email", passengerId)
                .retrieve()
                .body(Map.class);
            return body != null ? body.get("email") : null;
        } catch (Exception e) {
            log.warn("Email lookup for passenger {} failed: {}", passengerId, e.getMessage());
            return null;
        }
    }
}
