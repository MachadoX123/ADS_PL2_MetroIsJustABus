package com.metroisjustabus.notifications.dto;

public record ApiErrorResponse(ErrorDetails error) {
    public record ErrorDetails(String code, String message) { }
}
