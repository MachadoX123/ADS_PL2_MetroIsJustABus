package com.metroisjustabus.core.domain;

import java.time.LocalDate;
import java.util.UUID;

public record TripOccurrence(UUID id, UUID plannedTripId, LocalDate serviceDate) {
}
