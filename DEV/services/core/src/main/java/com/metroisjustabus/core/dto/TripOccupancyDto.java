package com.metroisjustabus.core.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record TripOccupancyDto<T>(LocalDate serviceDate, List<T> trips) {

    public record PublicTrip(UUID plannedTripId, Integer capacity, Integer availableSeats, Boolean full) {}

    public record StaffTrip(UUID plannedTripId, Integer capacity, Integer availableSeats, Boolean full,
            Long occupancy) {

        public PublicTrip publicView() {
            return new PublicTrip(plannedTripId, capacity, availableSeats, full);
        }
    }
}
