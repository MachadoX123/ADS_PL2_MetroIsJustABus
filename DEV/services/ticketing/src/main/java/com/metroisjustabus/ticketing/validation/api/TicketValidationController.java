package com.metroisjustabus.ticketing.validation.api;

import com.metroisjustabus.ticketing.api.TicketingApiException;
import com.metroisjustabus.ticketing.security.TicketingPrincipal;
import com.metroisjustabus.ticketing.validation.TicketValidationService;
import com.metroisjustabus.ticketing.validation.TicketValidationService.Request;
import com.metroisjustabus.ticketing.validation.TicketValidationService.Result;
import com.metroisjustabus.ticketing.validation.api.dto.CreateTicketValidationRequest;
import com.metroisjustabus.ticketing.validation.api.dto.TicketValidationResponse;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TicketValidationController {

    public static final String PATH = "/api/v1/ticketing/validations";

    private final TicketValidationService service;

    public TicketValidationController(TicketValidationService service) {
        this.service = service;
    }

    @PostMapping(PATH)
    public ResponseEntity<TicketValidationResponse> validate(
            @AuthenticationPrincipal TicketingPrincipal operator,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader(value = "X-Correlation-ID", required = false) String correlationId,
            @Valid @RequestBody CreateTicketValidationRequest request) {
        if (operator == null || !"staff".equals(operator.role())) {
            throw TicketingApiException.forbidden("FORBIDDEN", "Staff permission is required");
        }

        Request command = new Request(request.ticketId(), request.plannedTripId(), parseDate(request.serviceDate()));
        // The security filter verifies the Bearer token before setting the principal.
        String jwt = authorization.substring("Bearer ".length()).trim();
        Result result = service.validate(command, operator.userId(), idempotencyKey, jwt, correlationId);

        HttpStatus status = result.replayed() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore())
                .body(new TicketValidationResponse(result.validationId(), result.ticketId(),
                        result.occurrenceId(), result.validatedAt(), result.outcome()));
    }

    private static LocalDate parseDate(String value) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException exception) {
            throw TicketingApiException.validation("serviceDate must be a valid ISO date");
        }
    }
}
