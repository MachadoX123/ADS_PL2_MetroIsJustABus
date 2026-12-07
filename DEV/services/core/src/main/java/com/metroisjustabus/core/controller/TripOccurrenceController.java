package com.metroisjustabus.core.controller;

import com.metroisjustabus.core.domain.TripOccurrence;
import com.metroisjustabus.core.dto.ApiErrorResponse;
import com.metroisjustabus.core.service.TripOccupancyService;
import com.metroisjustabus.core.service.TripOccupancyService.ScheduledOccurrence;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TripOccurrenceController {

    public static final String PATH = "/api/v1/trip-occurrences/{plannedTripId}/{serviceDate}";

    private final TripOccupancyService occupancy;

    public TripOccurrenceController(TripOccupancyService occupancy) {
        this.occupancy = occupancy;
    }

    @PutMapping(PATH)
    public OccurrenceResponse resolve(@PathVariable String plannedTripId, @PathVariable String serviceDate) {
        UUID tripId;
        LocalDate date;
        try {
            tripId = UUID.fromString(plannedTripId);
            date = LocalDate.parse(serviceDate);
        } catch (IllegalArgumentException | DateTimeParseException exception) {
            throw new InvalidOccurrenceRequestException(exception);
        }
        if (!tripId.toString().equalsIgnoreCase(plannedTripId) || serviceDate.length() != 10 || date.getYear() < 1) {
            throw new InvalidOccurrenceRequestException();
        }

        ScheduledOccurrence scheduled = occupancy.resolveScheduledOccurrence(tripId, date);
        TripOccurrence occurrence = scheduled.occurrence();
        return new OccurrenceResponse(occurrence.id(), occurrence.plannedTripId(), occurrence.serviceDate(),
                scheduled.scheduledDeparture(), scheduled.scheduledArrival());
    }

    @ExceptionHandler(InvalidOccurrenceRequestException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidRequest() {
        return ResponseEntity.badRequest().body(new ApiErrorResponse(new ApiErrorResponse.ErrorDetails(
                "VALIDATION_ERROR", "A valid planned trip UUID and service date in YYYY-MM-DD format are required")));
    }

    public record OccurrenceResponse(UUID occurrenceId, UUID plannedTripId, LocalDate serviceDate,
                                     Instant scheduledDeparture, Instant scheduledArrival) {}

    private static class InvalidOccurrenceRequestException extends RuntimeException {
        InvalidOccurrenceRequestException() {}

        InvalidOccurrenceRequestException(RuntimeException cause) {
            super(cause);
        }
    }
}
