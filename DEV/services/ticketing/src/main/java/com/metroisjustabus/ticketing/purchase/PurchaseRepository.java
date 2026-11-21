package com.metroisjustabus.ticketing.purchase;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Pageable;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PurchaseRepository extends JpaRepository<Purchase, UUID> {
    Optional<Purchase> findByPassengerIdAndIdempotencyKey(UUID passengerId, String idempotencyKey);
    Optional<Purchase> findByIdAndPassengerId(UUID id, UUID passengerId);

    /** Bounded, opt-in recovery scanning; no notification or Core dependency. */
    @Query("""
           select p.id from Purchase p
           where p.status in ('PENDING_PAYMENT', 'PAYMENT_UNKNOWN', 'PAYMENT_APPROVED',
                              'COMPENSATING', 'COMPENSATION_PENDING')
             and p.updatedAt < :before and p.recoveryAttempts < :maxAttempts
             and (p.recoveryLeaseUntil is null or p.recoveryLeaseUntil < :now)
           order by p.updatedAt asc
           """)
    List<UUID> findRecoveryCandidates(@Param("before") Instant before,
                                      @Param("now") Instant now,
                                      @Param("maxAttempts") int maxAttempts,
                                      Pageable limit);

    /** Must be invoked within a transaction by purchase finalization/recovery logic. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Purchase p where p.id = :id")
    Optional<Purchase> findByIdForUpdate(@Param("id") UUID id);
}
