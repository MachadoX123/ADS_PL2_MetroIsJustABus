package com.metroisjustabus.ticketing.api;

import org.springframework.http.HttpStatus;

/** Explicit, safe-to-expose application errors for later Ticketing controllers/services. */
public final class TicketingApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    private TicketingApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus status() { return status; }
    public String code() { return code; }

    public static TicketingApiException validation(String message) {
        return new TicketingApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message);
    }

    public static TicketingApiException notFound(String code, String message) {
        return new TicketingApiException(HttpStatus.NOT_FOUND, code, message);
    }

    public static TicketingApiException conflict(String code, String message) {
        return new TicketingApiException(HttpStatus.CONFLICT, code, message);
    }

    public static TicketingApiException businessRule(String code, String message) {
        return new TicketingApiException(HttpStatus.UNPROCESSABLE_ENTITY, code, message);
    }

    public static TicketingApiException unauthorized(String code, String message) {
        return new TicketingApiException(HttpStatus.UNAUTHORIZED, code, message);
    }

    public static TicketingApiException forbidden(String code, String message) {
        return new TicketingApiException(HttpStatus.FORBIDDEN, code, message);
    }

    public static TicketingApiException unavailable(String code, String message) {
        return new TicketingApiException(HttpStatus.SERVICE_UNAVAILABLE, code, message);
    }
}
