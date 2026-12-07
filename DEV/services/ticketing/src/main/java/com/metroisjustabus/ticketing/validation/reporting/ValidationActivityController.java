package com.metroisjustabus.ticketing.validation.reporting;

import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ValidationActivityController {
    public static final String PATH = "/api/v1/ticketing/staff/validation-activity";
    private final ValidationActivityService activity;

    public ValidationActivityController(ValidationActivityService activity) {
        this.activity = activity;
    }

    @GetMapping(PATH)
    public ResponseEntity<ValidationActivityReport> report(
            @Valid @ModelAttribute ValidationActivityQuery query,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
            @RequestHeader(value = "X-Correlation-ID", required = false) String correlationId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(activity.report(query, authorization, correlationId));
    }
}
