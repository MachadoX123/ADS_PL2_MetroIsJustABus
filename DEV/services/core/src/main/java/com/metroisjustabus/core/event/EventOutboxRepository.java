package com.metroisjustabus.core.event;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface EventOutboxRepository extends JpaRepository<EventOutbox, UUID> {

    @Query("SELECT e FROM EventOutbox e WHERE e.published = false ORDER BY e.createdAt ASC")
    List<EventOutbox> findUnpublished();
}
