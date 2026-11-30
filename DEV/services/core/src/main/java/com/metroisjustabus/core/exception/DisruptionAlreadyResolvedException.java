package com.metroisjustabus.core.exception;

/**
 * Exception thrown when attempting to resolve an already-resolved disruption (RF-009).
 * Maps to HTTP 409 Conflict with error code DISRUPTION_ALREADY_RESOLVED.
 */
public class DisruptionAlreadyResolvedException extends RuntimeException {

    public DisruptionAlreadyResolvedException(String message) {
        super(message);
    }
}
