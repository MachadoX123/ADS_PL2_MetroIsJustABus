package com.metroisjustabus.ticketing.validation.events;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "ticketing.validation.outbox.enabled", havingValue = "true")
class ValidationOutboxWorker {

    private final ValidationOutboxPublisher publisher;

    ValidationOutboxWorker(ValidationOutboxPublisher publisher) {
        this.publisher = publisher;
    }

    @Scheduled(fixedDelayString = "${ticketing.validation.outbox.interval-ms:1000}")
    void publishPending() {
        publisher.publishPending();
    }
}
