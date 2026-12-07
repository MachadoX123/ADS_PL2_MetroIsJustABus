package com.metroisjustabus.core.event;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventOutboxRepository extends JpaRepository<EventOutbox, UUID> {
}
