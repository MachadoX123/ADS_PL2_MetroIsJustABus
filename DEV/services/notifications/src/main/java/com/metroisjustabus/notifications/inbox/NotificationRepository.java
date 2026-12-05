package com.metroisjustabus.notifications.inbox;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    List<Notification> findByPassengerIdOrderByCreatedAtDesc(UUID passengerId);

    @Query("SELECT n FROM Notification n WHERE n.passengerId = :passengerId AND n.readAt IS NULL ORDER BY n.createdAt DESC")
    List<Notification> findUnreadByPassengerId(@Param("passengerId") UUID passengerId);

    Optional<Notification> findByIdAndPassengerId(UUID id, UUID passengerId);

    boolean existsByEventIdAndPassengerIdAndChannel(UUID eventId, UUID passengerId, String channel);
}
