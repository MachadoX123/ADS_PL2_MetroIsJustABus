package com.metroisjustabus.core.domain;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for Disruption entity.
 * Provides queries for listing disruptions and finding active disruptions
 * affecting specific lines, stops, or trips (RF-008, RF-011, RF-013).
 */
@Repository
public interface DisruptionRepository extends JpaRepository<Disruption, UUID> {

    List<Disruption> findAllByStatus(DisruptionStatus status);

    List<Disruption> findAllByStatusOrderByCreatedAtDesc(DisruptionStatus status);

    List<Disruption> findAllByOrderByCreatedAtDesc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM Disruption d WHERE d.id = :id")
    Optional<Disruption> findByIdForUpdate(@Param("id") UUID id);

    /**
     * Finds ACTIVE disruptions affecting a specific line (scope LINE or STOPS on stops of that line).
     */
    @Query("SELECT d FROM Disruption d WHERE d.status = 'ACTIVE' AND d.line.id = :lineId")
    List<Disruption> findActiveByLineId(@Param("lineId") UUID lineId);

    /**
     * Finds ACTIVE disruptions affecting a specific planned trip (scope TRIPS or LINE via schedule).
     */
    @Query("SELECT d FROM Disruption d WHERE d.status = 'ACTIVE' AND d.plannedTrip.id = :tripId")
    List<Disruption> findActiveByPlannedTripId(@Param("tripId") UUID tripId);

    /**
     * Finds ACTIVE disruptions whose stop_ids JSONB array contains the given stop ID.
     */
    @Query(value = "SELECT * FROM disruptions d WHERE d.status = 'ACTIVE' AND d.stop_ids @> to_jsonb(CAST(:stopId AS uuid))",
           nativeQuery = true)
    List<Disruption> findActiveByStopId(@Param("stopId") String stopId);

    /**
     * Finds ACTIVE STOPS-scope disruptions whose stop_ids intersect with stops served by the given line.
     */
    @Query(value = "SELECT d.* FROM disruptions d " +
           "WHERE d.status = 'ACTIVE' AND d.scope_type = 'STOPS' AND d.stop_ids IS NOT NULL " +
           "AND EXISTS (SELECT 1 FROM line_stops ls WHERE ls.line_id = :lineId " +
           "AND ls.stop_id::text IN (SELECT jsonb_array_elements_text(d.stop_ids)))",
           nativeQuery = true)
    List<Disruption> findActiveByLineStops(@Param("lineId") UUID lineId);

    /**
     * Finds ACTIVE disruptions affecting a line directly or through its active trips.
     */
    @Query("""
            SELECT d FROM Disruption d
            LEFT JOIN d.plannedTrip trip LEFT JOIN trip.schedule schedule
            WHERE d.status = 'ACTIVE' AND (d.line.id = :lineId
                OR (schedule.line.id = :lineId AND schedule.isActive = TRUE AND trip.isActive = TRUE))
            """)
    List<Disruption> findActiveByLineIdIncludingTrips(@Param("lineId") UUID lineId);

    Optional<Disruption> findByIdAndStatus(UUID id, DisruptionStatus status);
}
