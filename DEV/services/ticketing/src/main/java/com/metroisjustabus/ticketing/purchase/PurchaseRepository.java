package com.metroisjustabus.ticketing.purchase;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PurchaseRepository extends JpaRepository<Purchase, UUID> {
    Optional<Purchase> findByPassengerIdAndIdempotencyKey(UUID passengerId, String idempotencyKey);
    Optional<Purchase> findByIdAndPassengerId(UUID id, UUID passengerId);

    /** Must be invoked within a transaction by future purchase finalization logic. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Purchase p where p.id = :id")
    Optional<Purchase> findByIdForUpdate(@Param("id") UUID id);
}
