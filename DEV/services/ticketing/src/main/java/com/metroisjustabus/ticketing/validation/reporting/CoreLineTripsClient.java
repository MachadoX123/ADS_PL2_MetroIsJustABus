package com.metroisjustabus.ticketing.validation.reporting;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.metroisjustabus.ticketing.api.TicketingApiException;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class CoreLineTripsClient {
    private static final ParameterizedTypeReference<List<TripReference>> TRIPS =
            new ParameterizedTypeReference<>() { };
    private final RestClient core;

    public CoreLineTripsClient(@Qualifier("coreRestClient") RestClient core) {
        this.core = core;
    }

    public List<UUID> tripIds(UUID lineId, String authorization, String correlationId) {
        try {
            var request = core.get().uri("/api/v1/staff/lines/{lineId}/planned-trips", lineId)
                    .header(HttpHeaders.AUTHORIZATION, authorization);
            if (correlationId != null && correlationId.matches("[A-Za-z0-9._:-]{1,128}")) {
                request.header("X-Correlation-ID", correlationId);
            }
            List<TripReference> trips = request.retrieve().body(TRIPS);
            if (trips == null || trips.stream().anyMatch(trip -> trip == null || trip.id() == null)) {
                throw unavailable();
            }
            return trips.stream().map(TripReference::id).distinct().toList();
        } catch (RestClientResponseException e) {
            throw switch (e.getStatusCode().value()) {
                case 401 -> TicketingApiException.unauthorized("UNAUTHORIZED", "Sign in again to view the report");
                case 403 -> TicketingApiException.forbidden("FORBIDDEN", "Staff permission is required");
                case 404 -> TicketingApiException.notFound("LINE_NOT_FOUND", "The selected line does not exist");
                default -> unavailable();
            };
        } catch (RestClientException e) {
            throw unavailable();
        }
    }

    private static TicketingApiException unavailable() {
        return TicketingApiException.unavailable("LINE_LOOKUP_UNAVAILABLE",
                "Could not load trips for the selected line. Please try again.");
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record TripReference(UUID id) { }
}
