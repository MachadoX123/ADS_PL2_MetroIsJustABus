package com.metroisjustabus.core.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for Schedule entity.
 * Aligned with design.md Migration Plan.
 */
@Repository
public interface ScheduleRepository extends JpaRepository<Schedule, UUID> {

    List<Schedule> findByLineId(UUID lineId);

    List<Schedule> findByLineIdOrderByNameAscIdAsc(UUID lineId);

    Optional<Schedule> findByIdAndLineId(UUID id, UUID lineId);

    @Query("""
            SELECT s FROM Schedule s
            WHERE s.line.id = :lineId AND s.line.isActive = true AND s.isActive = true
            """)
    List<Schedule> findByLineIdAndIsActiveTrue(UUID lineId);

    @Query("""
            SELECT s FROM Schedule s
            WHERE s.line.id = :lineId AND s.line.isActive = true AND s.isActive = true
                AND CAST(s.dayOfWeek AS string) = :dayOfWeek
                AND CAST(s.operationalCondition AS string) = :operationalCondition
            """)
    List<Schedule> findActiveByLineAndCondition(UUID lineId, String dayOfWeek, String operationalCondition);

    @Query("""
            SELECT s FROM Schedule s
            WHERE s.line.id = :lineId AND s.line.isActive = true AND s.isActive = true
            ORDER BY s.dayOfWeek ASC
            """)
    List<Schedule> findByLineIdAndIsActiveTrueOrderByDayOfWeekAsc(
            UUID lineId);

    @Query("""
            SELECT s FROM Schedule s
            WHERE s.id = :id AND s.line.isActive = true AND s.isActive = true
            """)
    Optional<Schedule> findByIdAndIsActiveTrue(UUID id);
}
