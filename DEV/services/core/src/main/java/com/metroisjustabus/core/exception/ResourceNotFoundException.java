package com.metroisjustabus.core.exception;

/**
 * Exception thrown when a requested resource is not found.
 * Used for returning appropriate HTTP 404 responses.
 * Aligned with conventions.md error handling.
 */
public class ResourceNotFoundException extends RuntimeException {

    private final String errorCode;

    public ResourceNotFoundException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
