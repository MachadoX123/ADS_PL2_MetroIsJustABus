package com.metroisjustabus.core.exception;

import java.util.UUID;

public class ValidationOccurrenceConflictException extends RuntimeException {

    public ValidationOccurrenceConflictException(UUID validationId) {
        super("Accepted validation " + validationId + " is already assigned to another trip occurrence");
    }
}
