package com.metroisjustabus.core.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Append-only repository for immutable disruption revision history (RF-055, RF-056).
 */
@Repository
public interface DisruptionHistoryRepository
        extends JpaRepository<DisruptionHistory, UUID>, JpaSpecificationExecutor<DisruptionHistory> {

    List<DisruptionHistory> findByDisruptionIdOrderByVersionAsc(UUID disruptionId);

    @Query("SELECT COALESCE(MAX(h.version), 0) FROM DisruptionHistory h WHERE h.disruptionId = :disruptionId")
    int findMaxVersionByDisruptionId(@Param("disruptionId") UUID disruptionId);
}
