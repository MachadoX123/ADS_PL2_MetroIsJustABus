package com.metroisjustabus.ticketing.catalogue;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketTypeRepository extends JpaRepository<TicketType, UUID> {
    Optional<TicketType> findByCode(String code);
    Optional<TicketType> findByCodeAndAvailableTrue(String code);
    List<TicketType> findByAvailableTrueOrderByCodeAsc();
}
