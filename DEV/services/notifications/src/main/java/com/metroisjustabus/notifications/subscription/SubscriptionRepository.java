package com.metroisjustabus.notifications.subscription;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SubscriptionRepository extends JpaRepository<Subscription, UUID> {

    List<Subscription> findByPassengerIdAndActiveTrue(UUID passengerId);

    Optional<Subscription> findByIdAndPassengerId(UUID id, UUID passengerId);

    boolean existsByPassengerIdAndTargetTypeAndTargetIdAndActiveTrue(
        UUID passengerId, TargetType targetType, UUID targetId);

    @Query("SELECT COUNT(s) > 0 FROM Subscription s WHERE s.passengerId = :passengerId "
        + "AND s.targetType = :targetType AND s.targetId = :targetId AND s.active = true "
        + "AND ((s.occurrenceDate IS NULL AND :occurrenceDate IS NULL) "
        + "OR s.occurrenceDate = :occurrenceDate)")
    boolean existsByPassengerAndTargetAndDate(
        @Param("passengerId") UUID passengerId,
        @Param("targetType") TargetType targetType,
        @Param("targetId") UUID targetId,
        @Param("occurrenceDate") java.time.LocalDate occurrenceDate);

    @Query("SELECT s FROM Subscription s WHERE s.active = true AND "
        + "((s.targetType = 'LINE' AND s.targetId IN :lineIds) "
        + "OR (s.targetType = 'STOP' AND s.targetId IN :stopIds) "
        + "OR (s.targetType = 'TRIP' AND s.targetId IN :tripIds) "
        + "OR (s.targetType = 'OCCURRENCE' AND s.targetId IN :tripIds))")
    List<Subscription> findMatchingSubscriptions(
        @Param("lineIds") List<UUID> lineIds,
        @Param("stopIds") List<UUID> stopIds,
        @Param("tripIds") List<UUID> tripIds);
}
