package com.metroisjustabus.ticketing.ticket;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

public interface TicketRepository extends JpaRepository<Ticket, UUID> {
    /** Scope in SQL, and fetch ticket type for the response without per-ticket lazy queries. */
    @EntityGraph(attributePaths = "ticketType")
    List<Ticket> findByPassengerIdOrderByCreatedAtDesc(UUID passengerId);
    Optional<Ticket> findByIdAndPassengerId(UUID id, UUID passengerId);
    Optional<Ticket> findByPurchase_Id(UUID purchaseId);
}
