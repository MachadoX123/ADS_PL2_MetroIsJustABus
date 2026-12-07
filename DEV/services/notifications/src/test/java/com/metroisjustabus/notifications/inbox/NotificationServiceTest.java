package com.metroisjustabus.notifications.inbox;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.metroisjustabus.notifications.exception.ResourceNotFoundException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository repository;

    @InjectMocks
    private NotificationService service;

    @Test
    void listNotifications_ReturnsOwnOnly() {
        UUID passengerId = UUID.randomUUID();
        when(repository.findByPassengerIdAndChannelOrderByCreatedAtDesc(passengerId, "IN_APP")).thenReturn(List.of());
        var result = service.listNotifications(passengerId, false);
        assertTrue(result.isEmpty());
        verify(repository).findByPassengerIdAndChannelOrderByCreatedAtDesc(passengerId, "IN_APP");
    }

    @Test
    void filterUnread_ReturnsOnlyUnread() {
        UUID passengerId = UUID.randomUUID();
        when(repository.findUnreadByPassengerIdAndChannel(passengerId, "IN_APP")).thenReturn(List.of());
        var result = service.listNotifications(passengerId, true);
        assertTrue(result.isEmpty());
        verify(repository).findUnreadByPassengerIdAndChannel(passengerId, "IN_APP");
    }

    @Test
    void markAsRead_SetsReadAt() {
        UUID passengerId = UUID.randomUUID();
        UUID notifId = UUID.randomUUID();
        Notification n = new Notification(passengerId, UUID.randomUUID(), "DISRUPTION_CREATED", "IN_APP", "t", "b");
        when(repository.findByIdAndPassengerId(notifId, passengerId)).thenReturn(Optional.of(n));

        var result = service.markAsRead(passengerId, notifId);

        assertNotNull(result.readAt());
        verify(repository).save(n);
    }

    @Test
    void markAsRead_NotFound_Throws404() {
        UUID passengerId = UUID.randomUUID();
        when(repository.findByIdAndPassengerId(any(), eq(passengerId))).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
            service.markAsRead(passengerId, UUID.randomUUID()));
    }
}
