package com.metroisjustabus.core.domain;

import org.springframework.data.jpa.repository.JpaRepository;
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

    Optional<Line> findByIdAndIsActiveTrue(UUID id);

    Optional<Line> findByName(String name);

    List<Line> findByNameContainingIgnoreCase(String name);
}
