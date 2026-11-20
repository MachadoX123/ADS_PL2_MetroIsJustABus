package com.metroisjustabus.ticketing.ticket;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketRepository extends JpaRepository<Ticket, UUID> {
    List<Ticket> findByPassengerIdOrderByCreatedAtDesc(UUID passengerId);
    Optional<Ticket> findByIdAndPassengerId(UUID id, UUID passengerId);
    Optional<Ticket> findByPurchase_Id(UUID purchaseId);
}
