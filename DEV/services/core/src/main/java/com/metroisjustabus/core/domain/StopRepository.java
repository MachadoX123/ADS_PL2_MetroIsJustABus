package com.metroisjustabus.core.domain;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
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

    List<Stop> findAllByOrderByNameAscIdAsc();

    List<Stop> findAllByIsActiveTrue();

    List<Stop> findAllByIsActiveTrueOrderByNameAsc();

    Optional<Stop> findByIdAndIsActiveTrue(UUID id);

    Optional<Stop> findByName(String name);

    List<Stop> findByNameContainingIgnoreCaseAndIsActiveTrue(String name);

    @Query("""
            SELECT s FROM Stop s JOIN s.lineStops ls
            WHERE ls.line.id = :lineId AND ls.line.isActive = true AND s.isActive = true
            ORDER BY ls.sequenceNumber ASC
            """)
    List<Stop> findByLineIdOrderBySequence(UUID lineId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT stop FROM Stop stop WHERE stop.id IN :ids ORDER BY stop.id")
    List<Stop> findAllByIdsForUpdate(List<UUID> ids);

    boolean existsByIdAndLineStopsLineIsActiveTrue(UUID id);

    @Query("SELECT s FROM Stop s JOIN s.lineStops ls WHERE ls.line.id = :lineId")
    List<Stop> findByLineId(UUID lineId);

    List<Stop> findByLatitudeAndLongitude(double latitude, double longitude);
}
