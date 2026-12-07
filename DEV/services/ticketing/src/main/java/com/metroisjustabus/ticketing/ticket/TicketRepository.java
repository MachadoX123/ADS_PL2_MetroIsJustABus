package com.metroisjustabus.ticketing.ticket;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TicketRepository extends JpaRepository<Ticket, UUID> {
    /** Scope in SQL, and fetch ticket type for the response without per-ticket lazy queries. */
    @EntityGraph(attributePaths = "ticketType")
    List<Ticket> findByPassengerIdOrderByCreatedAtDesc(UUID passengerId);
    Optional<Ticket> findByIdAndPassengerId(UUID id, UUID passengerId);
    Optional<Ticket> findByPurchase_Id(UUID purchaseId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Ticket t where t.id = :id")
    Optional<Ticket> findByIdForUpdate(@Param("id") UUID id);
}
