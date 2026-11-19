package com.metroisjustabus.core.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for Stop entity.
 * Aligned with design.md Migration Plan.
 */
@Repository
public interface StopRepository extends JpaRepository<Stop, UUID> {

    List<Stop> findAllByOrderByNameAsc();

    Optional<Stop> findById(UUID id);

    Optional<Stop> findByName(String name);

    List<Stop> findByNameContainingIgnoreCase(String name);

    @Query("SELECT s FROM Stop s JOIN s.lineStops ls WHERE ls.line.id = :lineId ORDER BY ls.sequenceNumber ASC")
    List<Stop> findByLineIdOrderBySequence(UUID lineId);

    @Query("SELECT s FROM Stop s JOIN s.lineStops ls WHERE ls.line.id = :lineId")
    List<Stop> findByLineId(UUID lineId);

    List<Stop> findByLatitudeAndLongitude(double latitude, double longitude);
}
