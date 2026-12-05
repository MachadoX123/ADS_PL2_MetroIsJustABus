package com.metroisjustabus.core.staff.network;

import com.metroisjustabus.core.staff.network.StaffNetworkDto.ConflictingTrip;
import java.util.List;
import org.springframework.http.HttpStatus;

final class StaffNetworkException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final List<ConflictingTrip> conflictingTrips;

    StaffNetworkException(HttpStatus status, String code, String message) {
        this(status, code, message, List.of());
    }

    StaffNetworkException(HttpStatus status, String code, String message, List<ConflictingTrip> conflictingTrips) {
        super(message);
        this.status = status;
        this.code = code;
        this.conflictingTrips = List.copyOf(conflictingTrips);
    }

    HttpStatus status() {
        return status;
    }

    String code() {
        return code;
    }

    List<ConflictingTrip> conflictingTrips() {
        return conflictingTrips;
    }
}
