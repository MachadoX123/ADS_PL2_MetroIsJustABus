package com.metroisjustabus.core.exception;

/**
 * Exception thrown when an email is already registered in the system.
 * Traceability: REQ-ACC-02, Scenario 2, TASK-ACC-04
 */
public class EmailAlreadyExistsException extends RuntimeException {

    public EmailAlreadyExistsException(String message) {
        super(message);
    }
}

