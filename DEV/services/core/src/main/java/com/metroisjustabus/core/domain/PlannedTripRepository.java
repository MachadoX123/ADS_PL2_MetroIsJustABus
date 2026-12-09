package com.metroisjustabus.core.domain;

import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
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

    @Query("""
            select trip from PlannedTrip trip
            join fetch trip.schedule schedule
            join fetch schedule.line line
            where line.id = :lineId
            order by schedule.name, schedule.id, trip.tripNumber, trip.id
            """)
    List<PlannedTrip> findAllByLineId(@Param("lineId") UUID lineId);

    Optional<PlannedTrip> findByIdAndScheduleId(UUID id, UUID scheduleId);

    Optional<PlannedTrip> findByScheduleIdAndTripNumber(UUID scheduleId, String tripNumber);

    boolean existsByIdAndSchedule_IdAndSchedule_Line_Id(UUID id, UUID scheduleId, UUID lineId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update PlannedTrip trip
            set trip.capacity = :capacity, trip.updatedAt = :updatedAt
            where trip.id = :tripId and trip.capacity <> :capacity
              and trip.schedule.id in (
                  select schedule.id from Schedule schedule
                  where schedule.id = :scheduleId and schedule.line.id = :lineId
              )
            """)
    int updateCapacity(@Param("tripId") UUID tripId, @Param("scheduleId") UUID scheduleId,
            @Param("lineId") UUID lineId, @Param("capacity") int capacity, @Param("updatedAt") Instant updatedAt);
}
