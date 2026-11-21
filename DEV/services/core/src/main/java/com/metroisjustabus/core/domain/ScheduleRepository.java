package com.metroisjustabus.core.domain;

import org.springframework.data.jpa.repository.JpaRepository;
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

    List<Schedule> findByLineIdAndIsActiveTrue(UUID lineId);

    List<Schedule> findByLineIdAndDayOfWeekAndOperationalCondition(
            UUID lineId, DayOfWeek dayOfWeek, OperationalCondition operationalCondition);

    List<Schedule> findByLineIdAndIsActiveTrueOrderByDayOfWeekAsc(
            UUID lineId);

    Optional<Schedule> findByIdAndIsActiveTrue(UUID id);
}
