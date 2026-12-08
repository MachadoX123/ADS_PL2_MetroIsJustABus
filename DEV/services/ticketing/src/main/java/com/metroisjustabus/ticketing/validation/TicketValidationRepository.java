package com.metroisjustabus.ticketing.validation;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface TicketValidationRepository
        extends JpaRepository<TicketValidation, UUID>, JpaSpecificationExecutor<TicketValidation> {

    Optional<TicketValidation> findByOperatorIdAndIdempotencyKey(UUID operatorId, String idempotencyKey);

    boolean existsByTicketIdAndOccurrenceId(UUID ticketId, UUID occurrenceId);
}
