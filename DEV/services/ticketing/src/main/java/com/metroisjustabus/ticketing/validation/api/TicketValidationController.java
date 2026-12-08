package com.metroisjustabus.ticketing.validation.api;

import com.metroisjustabus.ticketing.api.TicketingApiException;
import com.metroisjustabus.ticketing.security.TicketingPrincipal;
import com.metroisjustabus.ticketing.validation.TicketValidationService;
import com.metroisjustabus.ticketing.validation.TicketValidationService.HistoryItem;
import com.metroisjustabus.ticketing.validation.TicketValidationService.HistoryQuery;
import com.metroisjustabus.ticketing.validation.TicketValidationService.Request;
import com.metroisjustabus.ticketing.validation.TicketValidationService.Result;
import com.metroisjustabus.ticketing.validation.api.dto.CreateTicketValidationRequest;
import com.metroisjustabus.ticketing.validation.api.dto.TicketValidationHistoryItemResponse;
import com.metroisjustabus.ticketing.validation.api.dto.TicketValidationResponse;
import jakarta.validation.Valid;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TicketValidationController {

    public static final String PATH = "/api/v1/ticketing/validations";
    private static final int DEFAULT_HISTORY_LIMIT = 50;

    private final TicketValidationService service;

    public TicketValidationController(TicketValidationService service) {
        this.service = service;
    }

    @GetMapping(PATH)
    public ResponseEntity<List<TicketValidationHistoryItemResponse>> listHistory(
            @AuthenticationPrincipal TicketingPrincipal operator,
            @RequestParam(required = false) UUID ticketId,
            @RequestParam(required = false) UUID plannedTripId,
            @RequestParam(required = false) String serviceDate,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(defaultValue = "" + DEFAULT_HISTORY_LIMIT) int limit) {
        requireStaff(operator);

        LocalDate parsedServiceDate = (serviceDate == null || serviceDate.isBlank())
                ? null
                : parseDate(serviceDate);
        HistoryQuery query = new HistoryQuery(ticketId, plannedTripId, parsedServiceDate, from, to, limit);
        List<TicketValidationHistoryItemResponse> items = service.queryHistory(query).stream()
                .map(TicketValidationController::toResponse)
                .toList();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(items);
    }

    @PostMapping(PATH)
    public ResponseEntity<TicketValidationResponse> validate(
            @AuthenticationPrincipal TicketingPrincipal operator,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader(value = "X-Correlation-ID", required = false) String correlationId,
            @Valid @RequestBody CreateTicketValidationRequest request) {
        requireStaff(operator);

        Request command = new Request(request.ticketId(), request.plannedTripId(), parseDate(request.serviceDate()));
        // The security filter verifies the Bearer token before setting the principal.
        String jwt = authorization.substring("Bearer ".length()).trim();
        Result result = service.validate(command, operator.userId(), idempotencyKey, jwt, correlationId);

        HttpStatus status = result.replayed() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore())
                .body(new TicketValidationResponse(result.validationId(), result.ticketId(),
                        result.occurrenceId(), result.validatedAt(), result.outcome()));
    }

    private static void requireStaff(TicketingPrincipal operator) {
        if (operator == null || !"staff".equalsIgnoreCase(operator.role())) {
            throw TicketingApiException.forbidden("FORBIDDEN", "Staff permission is required");
        }
    }

    private static TicketValidationHistoryItemResponse toResponse(HistoryItem item) {
        return new TicketValidationHistoryItemResponse(
                item.validationId(),
                item.ticketId(),
                item.ticketTypeCode(),
                item.ticketTypeName(),
                item.occurrenceId(),
                item.plannedTripId(),
                item.serviceDate(),
                item.operatorId(),
                item.validatedAt(),
                item.outcome());
    }

    private static LocalDate parseDate(String value) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException exception) {
            throw TicketingApiException.validation("serviceDate must be a valid ISO date");
        }
    }
}
