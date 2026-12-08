package com.metroisjustabus.ticketing.catalogue;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TicketTypeRepository extends JpaRepository<TicketType, UUID> {
    Optional<TicketType> findByCode(String code);
    Optional<TicketType> findByCodeAndAvailableTrue(String code);
    List<TicketType> findByAvailableTrueOrderByCodeAsc();
    List<TicketType> findByCodeInOrderByCodeAsc(Set<String> codes);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select t from TicketType t where t.id = :id")
    Optional<TicketType> findForPurchase(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TicketType t where t.id = :id and t.code in :codes")
    Optional<TicketType> findManagedForUpdate(@Param("id") UUID id, @Param("codes") Set<String> codes);
}
