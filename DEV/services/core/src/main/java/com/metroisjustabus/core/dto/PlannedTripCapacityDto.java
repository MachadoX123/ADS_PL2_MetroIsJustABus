package com.metroisjustabus.core.dto;

import java.util.UUID;

public record PlannedTripCapacityDto(UUID plannedTripId, int capacity) {
}
