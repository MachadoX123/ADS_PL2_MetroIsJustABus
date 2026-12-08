package com.metroisjustabus.notifications.event;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.metroisjustabus.notifications.inbox.Notification;
import com.metroisjustabus.notifications.inbox.NotificationRepository;
import com.metroisjustabus.notifications.preferences.NotificationPreferenceService;
import com.metroisjustabus.notifications.subscription.Subscription;
import com.metroisjustabus.notifications.subscription.SubscriptionRepository;
import com.metroisjustabus.notifications.subscription.TargetType;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationMatchingEngineTest {

    @Mock
    private SubscriptionRepository subscriptionRepository;
    @Mock
    private NotificationRepository notificationRepository;
    @Mock
    private NotificationPreferenceService preferenceService;
    @Mock
    private NotificationDispatcher dispatcher;

    @InjectMocks
    private NotificationMatchingEngine engine;

    private UUID passengerId;
    private UUID eventId;

    @BeforeEach
    void setUp() {
        passengerId = UUID.randomUUID();
        eventId = UUID.randomUUID();
    }

    private DomainEvent lineEvent(UUID lineId) {
        return new DomainEvent(eventId, "DISRUPTION_CREATED", Instant.now(),
            "LINE", lineId, lineId, List.of(), null, "Heavy traffic");
    }

    @Test
    void processDisruptionCreated_MatchesLineSubscriptions_CreatesBothChannels() {
        UUID lineId = UUID.randomUUID();
        Subscription sub = new Subscription(passengerId, TargetType.LINE, lineId, null);

        when(subscriptionRepository.findMatchingSubscriptions(List.of(lineId), List.of(), List.of()))
            .thenReturn(List.of(sub));
        when(preferenceService.isEventTypeEnabled(passengerId, "DISRUPTION_CREATED")).thenReturn(true);
        when(preferenceService.isChannelEnabled(passengerId, "EMAIL")).thenReturn(true);
        when(notificationRepository.existsByEventIdAndPassengerIdAndChannel(any(), any(), any()))
            .thenReturn(false);
        when(notificationRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        engine.processEvent(lineEvent(lineId));

        verify(notificationRepository, times(2)).saveAndFlush(any());
        verify(dispatcher).dispatchInApp(any(), eq(passengerId), eq(eventId), anyString(), anyString());
        verify(dispatcher).dispatchEmail(any(), eq(passengerId), eq(eventId), anyString(), anyString());
    }

    @Test
    void inAppAlwaysDelivered_EmailOnlyWhenOptedIn() {
        UUID lineId = UUID.randomUUID();
        Subscription sub = new Subscription(passengerId, TargetType.LINE, lineId, null);

        when(subscriptionRepository.findMatchingSubscriptions(List.of(lineId), List.of(), List.of()))
            .thenReturn(List.of(sub));
        when(preferenceService.isEventTypeEnabled(passengerId, "DISRUPTION_CREATED")).thenReturn(true);
        // EMAIL not enabled — only IN_APP should be created (mandatory per RF-045/AS-14)
        when(preferenceService.isChannelEnabled(passengerId, "EMAIL")).thenReturn(false);
        when(notificationRepository.existsByEventIdAndPassengerIdAndChannel(any(), any(), any()))
            .thenReturn(false);
        when(notificationRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        engine.processEvent(lineEvent(lineId));

        // Only 1 notification (IN_APP), email dispatcher never called
        verify(notificationRepository, times(1)).saveAndFlush(any());
        verify(dispatcher).dispatchInApp(any(), eq(passengerId), eq(eventId), anyString(), anyString());
        verify(dispatcher, never()).dispatchEmail(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void noMatchingSubscription_NoNotification() {
        when(subscriptionRepository.findMatchingSubscriptions(any(), anyList(), any()))
            .thenReturn(List.of());

        engine.processEvent(lineEvent(UUID.randomUUID()));

        verify(notificationRepository, never()).saveAndFlush(any());
    }

    @Test
    void dedupOnEventPassengerChannel_SuppressesDuplicate() {
        UUID lineId = UUID.randomUUID();
        Subscription sub = new Subscription(passengerId, TargetType.LINE, lineId, null);

        when(subscriptionRepository.findMatchingSubscriptions(List.of(lineId), List.of(), List.of()))
            .thenReturn(List.of(sub));
        when(preferenceService.isEventTypeEnabled(passengerId, "DISRUPTION_CREATED")).thenReturn(true);
        when(preferenceService.isChannelEnabled(passengerId, "EMAIL")).thenReturn(false);
        // Simulate redelivery: IN_APP notification already exists
        when(notificationRepository.existsByEventIdAndPassengerIdAndChannel(eventId, passengerId, "IN_APP"))
            .thenReturn(true);

        engine.processEvent(lineEvent(lineId));

        verify(notificationRepository, never()).saveAndFlush(any());
        verify(dispatcher, never()).dispatchInApp(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void respectsDisabledEventTypes_SkipsNotification() {
        UUID lineId = UUID.randomUUID();
        Subscription sub = new Subscription(passengerId, TargetType.LINE, lineId, null);

        when(subscriptionRepository.findMatchingSubscriptions(List.of(lineId), List.of(), List.of()))
            .thenReturn(List.of(sub));
        when(preferenceService.isEventTypeEnabled(passengerId, "DISRUPTION_CREATED")).thenReturn(false);

        engine.processEvent(lineEvent(lineId));

        verify(notificationRepository, never()).saveAndFlush(any());
    }
}
