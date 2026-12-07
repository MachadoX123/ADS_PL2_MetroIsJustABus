package com.metroisjustabus.notifications.subscription;

import com.metroisjustabus.notifications.coreclient.CoreClient;
import com.metroisjustabus.notifications.exception.InvalidTargetException;
import com.metroisjustabus.notifications.exception.ResourceNotFoundException;
import com.metroisjustabus.notifications.exception.SubscriptionAlreadyExistsException;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SubscriptionService {

    private final SubscriptionRepository subscriptionRepository;
    private final CoreClient coreClient;

    public SubscriptionService(SubscriptionRepository subscriptionRepository, CoreClient coreClient) {
        this.subscriptionRepository = subscriptionRepository;
        this.coreClient = coreClient;
    }

    @Transactional
    public SubscriptionResponse createSubscription(UUID passengerId, CreateSubscriptionRequest request) {
        if (subscriptionRepository.existsByPassengerAndTargetAndDate(
                passengerId, request.targetType(), request.targetId(), request.occurrenceDate())) {
            throw new SubscriptionAlreadyExistsException("You are already subscribed to this target.");
        }
        // 422 INVALID_TARGET if the target does not exist in Core (RF-038)
        if (!coreClient.targetExists(request.targetType().name(), request.targetId())) {
            throw new InvalidTargetException(
                "Target " + request.targetType() + " " + request.targetId() + " does not exist.");
        }
        Subscription subscription = new Subscription(
            passengerId, request.targetType(), request.targetId(), request.occurrenceDate());
        return SubscriptionResponse.from(subscriptionRepository.save(subscription));
    }

    @Transactional(readOnly = true)
    public List<SubscriptionResponse> listSubscriptions(UUID passengerId) {
        return subscriptionRepository.findByPassengerIdAndActiveTrue(passengerId).stream()
            .map(SubscriptionResponse::from)
            .collect(Collectors.toList());
    }

    @Transactional
    public void cancelSubscription(UUID passengerId, UUID subscriptionId) {
        Subscription subscription = subscriptionRepository.findByIdAndPassengerId(subscriptionId, passengerId)
            .orElseThrow(() -> new ResourceNotFoundException(
                "SUBSCRIPTION_NOT_FOUND", "Subscription not found."));
        subscription.setActive(false);
        subscriptionRepository.save(subscription);
    }
}
