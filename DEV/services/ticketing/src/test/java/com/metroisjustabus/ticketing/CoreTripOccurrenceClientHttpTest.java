package com.metroisjustabus.ticketing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.metroisjustabus.ticketing.api.TicketingApiException;
import com.metroisjustabus.ticketing.validation.CoreTripOccurrenceClient;
import com.metroisjustabus.ticketing.validation.CoreTripOccurrenceClient.Occurrence;
import java.net.SocketTimeoutException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class CoreTripOccurrenceClientHttpTest {

    private static final UUID PLANNED_TRIP_ID = UUID.randomUUID();
    private static final LocalDate DEPARTURE_DATE = LocalDate.of(2026, 11, 28);
    private static final Instant DEPARTURE = Instant.parse("2026-11-28T23:50:00Z");
    private static final Instant ARRIVAL = Instant.parse("2026-11-29T00:15:00Z");
    private static final String BASE_URL = "http://core:8080";
    private static final String REQUEST_URL = BASE_URL + "/api/v1/trip-occurrences/"
            + PLANNED_TRIP_ID + "/" + DEPARTURE_DATE;

    private final RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
    private final MockRestServiceServer core = MockRestServiceServer.bindTo(builder).build();
    private final CoreTripOccurrenceClient client = new CoreTripOccurrenceClient(builder.build());

    @Test
    void resolve_KnownTripAndDepartureDate_ForwardsStaffTokenAndCorrelationId() {
        UUID occurrenceId = UUID.randomUUID();
        core.expect(requestTo(REQUEST_URL))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(header("Authorization", "Bearer staff-fixture"))
                .andExpect(header("X-Correlation-ID", "validation-42"))
                .andRespond(withSuccess("""
                        {"occurrenceId":"%s","plannedTripId":"%s","serviceDate":"%s",
                         "scheduledDeparture":"%s","scheduledArrival":"%s"}
                        """.formatted(occurrenceId, PLANNED_TRIP_ID, DEPARTURE_DATE, DEPARTURE, ARRIVAL),
                        MediaType.APPLICATION_JSON));

        assertEquals(new Occurrence(occurrenceId, PLANNED_TRIP_ID, DEPARTURE_DATE, DEPARTURE, ARRIVAL),
                client.resolve(PLANNED_TRIP_ID, DEPARTURE_DATE, "staff-fixture", "validation-42"));
        core.verify();
    }

    @ParameterizedTest
    @CsvSource({"PLANNED_TRIP_NOT_FOUND", "TRIP_NOT_SCHEDULED"})
    void resolve_KnownCoreNotFoundReason_PreservesRejection(String code) {
        core.expect(requestTo(REQUEST_URL)).andRespond(withStatus(HttpStatus.NOT_FOUND)
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {"error":{"code":"%s","message":"Core rejected the trip"}}
                        """.formatted(code)));

        assertFailure(HttpStatus.NOT_FOUND, code);
    }

    @ParameterizedTest
    @CsvSource({
        "400, 400, VALIDATION_ERROR",
        "401, 401, INVALID_TOKEN",
        "403, 403, FORBIDDEN",
        "404, 503, CORE_OCCURRENCE_UNAVAILABLE",
        "503, 503, CORE_OCCURRENCE_UNAVAILABLE"
    })
    void resolve_CoreHttpError_MapsExpectedStatusAndCode(int upstream, int expected, String code) {
        core.expect(requestTo(REQUEST_URL)).andRespond(withStatus(HttpStatus.valueOf(upstream)));

        assertFailure(HttpStatus.valueOf(expected), code);
    }

    @Test
    void resolve_MismatchedServiceDate_RejectsCoreResponse() {
        core.expect(requestTo(REQUEST_URL)).andRespond(withSuccess("""
                {"occurrenceId":"%s","plannedTripId":"%s","serviceDate":"%s",
                 "scheduledDeparture":"%s","scheduledArrival":"%s"}
                """.formatted(UUID.randomUUID(), PLANNED_TRIP_ID, DEPARTURE_DATE.plusDays(1), DEPARTURE, ARRIVAL),
                MediaType.APPLICATION_JSON));

        assertFailure(HttpStatus.SERVICE_UNAVAILABLE, "CORE_OCCURRENCE_UNAVAILABLE");
    }

    @ParameterizedTest
    @CsvSource({"null", "\"2026-11-28T23:00:00Z\""})
    void resolve_MissingOrReversedTimetable_RejectsCoreResponse(String arrival) {
        core.expect(requestTo(REQUEST_URL)).andRespond(withSuccess("""
                {"occurrenceId":"%s","plannedTripId":"%s","serviceDate":"%s",
                 "scheduledDeparture":"%s","scheduledArrival":%s}
                """.formatted(UUID.randomUUID(), PLANNED_TRIP_ID, DEPARTURE_DATE, DEPARTURE, arrival),
                MediaType.APPLICATION_JSON));

        assertFailure(HttpStatus.SERVICE_UNAVAILABLE, "CORE_OCCURRENCE_UNAVAILABLE");
    }

    @Test
    void resolve_CoreTimeout_FailsWithServiceUnavailable() {
        core.expect(requestTo(REQUEST_URL))
                .andRespond(withException(new SocketTimeoutException("Core fixture timed out")));

        assertFailure(HttpStatus.SERVICE_UNAVAILABLE, "CORE_OCCURRENCE_UNAVAILABLE");
    }

    private void assertFailure(HttpStatus status, String code) {
        TicketingApiException exception = assertThrows(TicketingApiException.class,
                () -> client.resolve(PLANNED_TRIP_ID, DEPARTURE_DATE, "staff-fixture", null));
        assertEquals(status, exception.status());
        assertEquals(code, exception.code());
        core.verify();
    }
}
