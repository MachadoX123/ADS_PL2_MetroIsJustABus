package com.metroisjustabus.core.controller;

import com.metroisjustabus.core.dto.ApiErrorResponse;
import com.metroisjustabus.core.dto.PlannedTripCapacityDto;
import com.metroisjustabus.core.dto.UpdatePlannedTripCapacityRequest;
import com.metroisjustabus.core.service.PlannedTripCapacityService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestController
public class PlannedTripCapacityController {

    public static final String PATH =
            "/api/v1/lines/{lineId}/schedules/{scheduleId}/planned-trips/{plannedTripId}/capacity";

    private final PlannedTripCapacityService service;

    public PlannedTripCapacityController(PlannedTripCapacityService service) {
        this.service = service;
    }

    @PutMapping(PATH)
    public PlannedTripCapacityDto updateCapacity(@PathVariable UUID lineId, @PathVariable UUID scheduleId,
            @PathVariable UUID plannedTripId, @Valid @RequestBody UpdatePlannedTripCapacityRequest request) {
        return service.updateCapacity(lineId, scheduleId, plannedTripId, request.capacity().intValue());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidBody() {
        return badRequest("A valid JSON request body is required");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidId() {
        return badRequest("Line, schedule, and planned trip IDs must be UUIDs");
    }

    private ResponseEntity<ApiErrorResponse> badRequest(String message) {
        return ResponseEntity.badRequest().body(
                new ApiErrorResponse(new ApiErrorResponse.ErrorDetails("VALIDATION_ERROR", message)));
    }
}
