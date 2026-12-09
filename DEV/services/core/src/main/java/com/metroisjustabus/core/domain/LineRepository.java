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
 * Repository for Line entity.
 * Aligned with design.md Migration Plan.
 */
@Repository
public interface LineRepository extends JpaRepository<Line, UUID> {

    List<Line> findAllByIsActiveTrue();

    List<Line> findAllByIsActiveTrueOrderByNameAsc();
    List<Line> findAllByOrderByNameAscIdAsc();

    Optional<Line> findByIdAndIsActiveTrue(UUID id);

    Optional<Line> findByName(String name);

    List<Line> findByNameContainingIgnoreCaseAndIsActiveTrue(String name);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT line FROM Line line WHERE line.id = :id")
    Optional<Line> findByIdForUpdate(UUID id);
}
