package com.metroisjustabus.core.service;

import com.metroisjustabus.core.domain.PlannedTripRepository;
import com.metroisjustabus.core.dto.PlannedTripCapacityDto;
import com.metroisjustabus.core.exception.ResourceNotFoundException;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlannedTripCapacityService {

    private final PlannedTripRepository trips;

    public PlannedTripCapacityService(PlannedTripRepository trips) {
        this.trips = trips;
    }

    @Transactional
    public PlannedTripCapacityDto updateCapacity(UUID lineId, UUID scheduleId, UUID plannedTripId, int capacity) {
        int updated = trips.updateCapacity(plannedTripId, scheduleId, lineId, capacity, Instant.now());
        if (updated == 0 && !trips.existsByIdAndSchedule_IdAndSchedule_Line_Id(plannedTripId, scheduleId, lineId)) {
            throw new ResourceNotFoundException("PLANNED_TRIP_NOT_FOUND",
                    "Planned trip was not found for the specified line and schedule");
        }
        return new PlannedTripCapacityDto(plannedTripId, capacity);
    }
}
