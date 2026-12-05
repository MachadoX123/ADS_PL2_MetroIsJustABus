package com.metroisjustabus.core.controller;

import com.metroisjustabus.core.dto.ApiErrorResponse;
import com.metroisjustabus.core.dto.TripOccupancyDto;
import com.metroisjustabus.core.dto.TripOccupancyDto.PublicTrip;
import com.metroisjustabus.core.dto.TripOccupancyDto.StaffTrip;
import com.metroisjustabus.core.service.TripOccupancyQueryService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestController
public class TripOccupancyQueryController {

    private static final String PUBLIC_PATH = "/api/v1/lines/{lineId}/trip-occupancy";
    public static final String STAFF_PATH = "/api/v1/lines/{lineId}/staff/trip-occupancy";
    private static final Pattern SERVICE_DATE_FORMAT = Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}");

    private final TripOccupancyQueryService query;
    private final Clock clock;

    public TripOccupancyQueryController(TripOccupancyQueryService query, Clock clock) {
        this.query = query;
        this.clock = clock;
    }

    @GetMapping(PUBLIC_PATH)
    public ResponseEntity<TripOccupancyDto<PublicTrip>> readPublic(@PathVariable UUID lineId,
            @RequestParam String serviceDate) {
        LocalDate date = parseDate(serviceDate);
        if (date.isBefore(LocalDate.now(clock))) {
            throw new InvalidServiceDateException("The service date must be today or later");
        }
        var trips = query.findByLineAndDate(lineId, date).stream().map(StaffTrip::publicView).toList();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new TripOccupancyDto<>(date, trips));
    }

    @GetMapping(STAFF_PATH)
    public ResponseEntity<TripOccupancyDto<StaffTrip>> readStaff(@PathVariable UUID lineId,
            @RequestParam String serviceDate) {
        LocalDate date = parseDate(serviceDate);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new TripOccupancyDto<>(date, query.findByLineAndDate(lineId, date)));
    }

    @ExceptionHandler(InvalidServiceDateException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidDate(InvalidServiceDateException exception) {
        return badRequest(exception.getMessage());
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiErrorResponse> handleMissingDate() {
        return badRequest("The serviceDate parameter is required");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidId() {
        return badRequest("The line ID must be a UUID");
    }

    private static LocalDate parseDate(String value) {
        String message = "The service date must be a valid date in YYYY-MM-DD format";
        if (!SERVICE_DATE_FORMAT.matcher(value).matches() || value.startsWith("0000")) {
            throw new InvalidServiceDateException(message);
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException exception) {
            throw new InvalidServiceDateException(message);
        }
    }

    private static ResponseEntity<ApiErrorResponse> badRequest(String message) {
        return ResponseEntity.badRequest().body(
                new ApiErrorResponse(new ApiErrorResponse.ErrorDetails("VALIDATION_ERROR", message)));
    }

    private static class InvalidServiceDateException extends RuntimeException {
        InvalidServiceDateException(String message) {
            super(message);
        }
    }
}
