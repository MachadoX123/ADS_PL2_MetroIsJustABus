package com.metroisjustabus.notifications.inbox;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    List<Notification> findByPassengerIdOrderByCreatedAtDesc(UUID passengerId);

    // Inbox queries: only IN_APP rows are surfaced to the app; EMAIL rows exist in this
    // table solely as FK targets for notification_deliveries and must not appear in the inbox.
    List<Notification> findByPassengerIdAndChannelOrderByCreatedAtDesc(UUID passengerId, String channel);

    @Query("SELECT n FROM Notification n WHERE n.passengerId = :passengerId AND n.channel = :channel AND n.readAt IS NULL ORDER BY n.createdAt DESC")
    List<Notification> findUnreadByPassengerIdAndChannel(@Param("passengerId") UUID passengerId, @Param("channel") String channel);

    Optional<Notification> findByIdAndPassengerId(UUID id, UUID passengerId);

    boolean existsByEventIdAndPassengerIdAndChannel(UUID eventId, UUID passengerId, String channel);
}
