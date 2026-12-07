package com.metroisjustabus.notifications.subscription;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.metroisjustabus.notifications.coreclient.CoreClient;
import com.metroisjustabus.notifications.exception.InvalidTargetException;
import com.metroisjustabus.notifications.exception.ResourceNotFoundException;
import com.metroisjustabus.notifications.exception.SubscriptionAlreadyExistsException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SubscriptionServiceTest {

    @Mock
    private SubscriptionRepository repository;

    @Mock
    private CoreClient coreClient;

    @InjectMocks
    private SubscriptionService service;

    private UUID passengerId;
    private UUID targetId;

    @BeforeEach
    void setUp() {
        passengerId = UUID.randomUUID();
        targetId = UUID.randomUUID();
    }

    @Test
    void createSubscription_Success_ReturnsResponse() {
        when(repository.existsByPassengerAndTargetAndDate(
                passengerId, TargetType.LINE, targetId, null)).thenReturn(false);
        when(coreClient.targetExists("LINE", targetId)).thenReturn(true);
        when(repository.save(any(Subscription.class))).thenAnswer(inv -> inv.getArgument(0));

        var result = service.createSubscription(passengerId,
            new CreateSubscriptionRequest(TargetType.LINE, targetId, null));

        assertEquals(passengerId, result.passengerId());
        assertEquals(TargetType.LINE, result.targetType());
        assertTrue(result.active());
    }

    @Test
    void createSubscription_InvalidTarget_Returns422() {
        when(repository.existsByPassengerAndTargetAndDate(
                passengerId, TargetType.LINE, targetId, null)).thenReturn(false);
        when(coreClient.targetExists("LINE", targetId)).thenReturn(false);

        assertThrows(InvalidTargetException.class, () ->
            service.createSubscription(passengerId,
                new CreateSubscriptionRequest(TargetType.LINE, targetId, null)));
    }

    @Test
    void createDuplicateSubscription_Returns409() {
        when(repository.existsByPassengerAndTargetAndDate(
                passengerId, TargetType.LINE, targetId, null)).thenReturn(true);

        assertThrows(SubscriptionAlreadyExistsException.class, () ->
            service.createSubscription(passengerId,
                new CreateSubscriptionRequest(TargetType.LINE, targetId, null)));
    }

    @Test
    void listSubscriptions_ReturnsOnlyOwn() {
        when(repository.findByPassengerIdAndActiveTrue(passengerId)).thenReturn(List.of());
        var result = service.listSubscriptions(passengerId);
        assertTrue(result.isEmpty());
        verify(repository).findByPassengerIdAndActiveTrue(passengerId);
    }

    @Test
    void cancelSubscription_Success_MarksInactive() {
        Subscription sub = new Subscription(passengerId, TargetType.LINE, targetId, null);
        when(repository.findByIdAndPassengerId(any(), eq(passengerId))).thenReturn(Optional.of(sub));

        service.cancelSubscription(passengerId, UUID.randomUUID());

        assertFalse(sub.isActive());
        verify(repository).save(sub);
    }

    @Test
    void cancelOtherPassengerSubscription_Returns404() {
        when(repository.findByIdAndPassengerId(any(), eq(passengerId))).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
            service.cancelSubscription(passengerId, UUID.randomUUID()));
    }
}
