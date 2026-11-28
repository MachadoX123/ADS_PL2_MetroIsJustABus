package com.metroisjustabus.core.domain;

import java.util.UUID;

public record TripOccupancyStatus(UUID occurrenceId, int capacity, long occupancy) {

    public boolean full() {
        return capacity > 0 && occupancy >= capacity;
    }
}
