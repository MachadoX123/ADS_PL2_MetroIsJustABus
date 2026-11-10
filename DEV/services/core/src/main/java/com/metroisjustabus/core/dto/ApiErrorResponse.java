package com.metroisjustabus.core.dto;

/**
 * Standardized API error response envelope.
 * Strictly adheres to conventions.md: { "error": { "code": "...", "message": "..." } }
 */
public record ApiErrorResponse(
    ErrorDetails error
) {
    public record ErrorDetails(
        String code,
        String message
    ) {}
}

