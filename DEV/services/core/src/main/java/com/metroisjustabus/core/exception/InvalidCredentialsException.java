package com.metroisjustabus.core.exception;

/**
 * Thrown when user credentials (email or password) are invalid during authentication.
 * Maps to HTTP 401 Unauthorized with standard code "INVALID_CREDENTIALS".
 * Traceability: RF-057, Scenarios 2, 3, TASK-AUTH-01
 */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException(String message) {
        super(message);
    }
}
