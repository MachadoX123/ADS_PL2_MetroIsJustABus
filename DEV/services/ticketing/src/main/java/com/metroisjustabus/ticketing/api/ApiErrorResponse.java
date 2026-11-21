package com.metroisjustabus.ticketing.api;

/** Shared API error envelope, identical in shape to the Core contract. */
public record ApiErrorResponse(ErrorDetails error) {
    public record ErrorDetails(String code, String message) { }

    public static ApiErrorResponse of(String code, String message) {
        return new ApiErrorResponse(new ErrorDetails(code, message));
    }
}
