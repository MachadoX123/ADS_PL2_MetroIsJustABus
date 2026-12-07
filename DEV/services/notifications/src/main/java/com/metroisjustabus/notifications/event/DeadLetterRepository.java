package com.metroisjustabus.notifications.event;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeadLetterRepository extends JpaRepository<DeadLetterEntry, UUID> {
}
