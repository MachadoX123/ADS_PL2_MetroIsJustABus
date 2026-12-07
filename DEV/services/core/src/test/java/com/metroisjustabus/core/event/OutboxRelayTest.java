package com.metroisjustabus.core.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

/**
 * Unit tests for the transactional outbox relay (RNF-005, RNF-008).
 * Test names follow Method_Scenario_ExpectedResult pattern.
 */
@ExtendWith(MockitoExtension.class)
class OutboxRelayTest {

    @Mock
    private EventOutboxRepository outboxRepository;

    @Mock
    private RabbitTemplate rabbitTemplate;

    @InjectMocks
    private OutboxRelay outboxRelay;

    private EventOutbox pendingEvent(String eventType) {
        return new EventOutbox(UUID.randomUUID(), eventType, "{\"eventType\":\"" + eventType + "\"}");
    }

    @Test
    @DisplayName("publishPendingEvents relays unpublished rows to the broker and marks them published")
    void publishPendingEvents_publishesPendingEvents() {
        EventOutbox event = pendingEvent("DISRUPTION_CREATED");
        when(outboxRepository.findUnpublished()).thenReturn(List.of(event));

        outboxRelay.publishPendingEvents();

        verify(rabbitTemplate).convertAndSend(
                eq(DisruptionEventPublisher.EXCHANGE), eq("disruption.created"), eq(event.getPayload()));
        assertThat(event.isPublished()).isTrue();
        verify(outboxRepository).save(event);
    }

    @Test
    @DisplayName("publishPendingEvents leaves the row unpublished when the broker call fails")
    void publishPendingEvents_brokerFailure_leavesUnpublished() {
        EventOutbox event = pendingEvent("SCHEDULE_CHANGED");
        when(outboxRepository.findUnpublished()).thenReturn(List.of(event));
        doThrow(new RuntimeException("broker down")).when(rabbitTemplate)
                .convertAndSend(anyString(), anyString(), anyString());

        outboxRelay.publishPendingEvents();

        assertThat(event.isPublished()).isFalse();
        verify(outboxRepository, never()).save(any(EventOutbox.class));
    }

    @Test
    @DisplayName("publishPendingEvents does nothing when there are no pending events")
    void publishPendingEvents_noPending_noBrokerCalls() {
        when(outboxRepository.findUnpublished()).thenReturn(List.of());

        outboxRelay.publishPendingEvents();

        verify(rabbitTemplate, never()).convertAndSend(anyString(), anyString(), anyString());
        verify(outboxRepository, never()).save(any(EventOutbox.class));
    }
}
