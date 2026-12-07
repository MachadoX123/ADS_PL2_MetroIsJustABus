package com.metroisjustabus.ticketing.validation;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketValidationRepository extends JpaRepository<TicketValidation, UUID> {

    Optional<TicketValidation> findByOperatorIdAndIdempotencyKey(UUID operatorId, String idempotencyKey);

    boolean existsByTicketIdAndOccurrenceId(UUID ticketId, UUID occurrenceId);
}
