package com.metroisjustabus.ticketing.validation;

import com.metroisjustabus.ticketing.api.ApiErrorResponse;
import com.metroisjustabus.ticketing.api.TicketingApiException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/** Resolves dated occurrences owned by Core. */
@Component
public class CoreTripOccurrenceClient {

    private static final String UNKNOWN_TRIP = "PLANNED_TRIP_NOT_FOUND";
    private static final String CORE_UNAVAILABLE = "CORE_OCCURRENCE_UNAVAILABLE";

    private final RestClient client;

    public CoreTripOccurrenceClient(@Qualifier("coreRestClient") RestClient client) {
        this.client = client;
    }

    public Occurrence resolve(UUID plannedTripId, LocalDate serviceDate, String jwt, String correlationId) {
        try {
            var request = client.put()
                    .uri("/api/v1/trip-occurrences/{plannedTripId}/{serviceDate}", plannedTripId, serviceDate)
                    .headers(headers -> headers.setBearerAuth(jwt));
            if (correlationId != null && correlationId.matches("[A-Za-z0-9._:-]{1,128}")) {
                request.header("X-Correlation-ID", correlationId);
            }
            Occurrence response = request.retrieve().body(Occurrence.class);

            if (response == null || response.occurrenceId() == null
                    || !plannedTripId.equals(response.plannedTripId())
                    || !serviceDate.equals(response.serviceDate())
                    || response.scheduledDeparture() == null || response.scheduledArrival() == null
                    || response.scheduledArrival().isBefore(response.scheduledDeparture())) {
                throw unavailable();
            }
            return response;
        } catch (RestClientResponseException exception) {
            throw mapCoreError(exception);
        } catch (RestClientException exception) {
            throw unavailable();
        }
    }

    private static TicketingApiException mapCoreError(RestClientResponseException exception) {
        return switch (exception.getStatusCode().value()) {
            case 400 -> TicketingApiException.validation("Invalid trip occurrence request");
            case 401 -> TicketingApiException.unauthorized("INVALID_TOKEN", "Invalid bearer token");
            case 403 -> TicketingApiException.forbidden("FORBIDDEN", "Staff permission is required");
            case 404 -> mapCoreNotFound(exception);
            default -> unavailable();
        };
    }

    private static TicketingApiException mapCoreNotFound(RestClientResponseException exception) {
        try {
            ApiErrorResponse response = exception.getResponseBodyAs(ApiErrorResponse.class);
            if (response == null || response.error() == null) {
                return unavailable();
            }
            return switch (response.error().code()) {
                case UNKNOWN_TRIP -> TicketingApiException.notFound(UNKNOWN_TRIP, "Planned trip was not found");
                case "TRIP_NOT_SCHEDULED" -> TicketingApiException.notFound(
                        "TRIP_NOT_SCHEDULED", "No usable trip timetable on the service date");
                case null, default -> unavailable();
            };
        } catch (RestClientException | IllegalStateException decodeException) {
            return unavailable();
        }
    }

    private static TicketingApiException unavailable() {
        return TicketingApiException.unavailable(CORE_UNAVAILABLE, "Core could not resolve the trip occurrence");
    }

    public record Occurrence(UUID occurrenceId, UUID plannedTripId, LocalDate serviceDate,
                             Instant scheduledDeparture, Instant scheduledArrival) { }
}
