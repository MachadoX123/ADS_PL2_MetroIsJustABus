package com.metroisjustabus.notifications.inbox;

import com.metroisjustabus.notifications.exception.ResourceNotFoundException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> listNotifications(UUID passengerId, boolean unreadOnly) {
        List<Notification> notifications = unreadOnly
            ? notificationRepository.findUnreadByPassengerId(passengerId)
            : notificationRepository.findByPassengerIdOrderByCreatedAtDesc(passengerId);
        return notifications.stream().map(NotificationResponse::from).collect(Collectors.toList());
    }

    @Transactional
    public NotificationResponse markAsRead(UUID passengerId, UUID notificationId) {
        Notification notification = notificationRepository.findByIdAndPassengerId(notificationId, passengerId)
            .orElseThrow(() -> new ResourceNotFoundException(
                "NOTIFICATION_NOT_FOUND", "Notification not found."));
        if (notification.getReadAt() == null) {
            notification.setReadAt(Instant.now());
            notificationRepository.save(notification);
        }
        return NotificationResponse.from(notification);
    }
}
