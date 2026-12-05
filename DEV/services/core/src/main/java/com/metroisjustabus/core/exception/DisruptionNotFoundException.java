package com.metroisjustabus.core.exception;

/**
 * Exception thrown when a disruption is not found (RF-009).
 * Maps to HTTP 404 with error code DISRUPTION_NOT_FOUND.
 */
public class DisruptionNotFoundException extends ResourceNotFoundException {

    public DisruptionNotFoundException(String message) {
        super("DISRUPTION_NOT_FOUND", message);
    }
}
