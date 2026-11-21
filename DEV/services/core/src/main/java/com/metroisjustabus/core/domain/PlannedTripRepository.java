package com.metroisjustabus.core.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for PlannedTrip entity.
 * Aligned with design.md Migration Plan.
 */
@Repository
public interface PlannedTripRepository extends JpaRepository<PlannedTrip, UUID> {

    List<PlannedTrip> findByScheduleId(UUID scheduleId);

    List<PlannedTrip> findByScheduleIdOrderByTripNumberAsc(UUID scheduleId);

    Optional<PlannedTrip> findByIdAndScheduleId(UUID id, UUID scheduleId);

    Optional<PlannedTrip> findByScheduleIdAndTripNumber(UUID scheduleId, String tripNumber);
}
