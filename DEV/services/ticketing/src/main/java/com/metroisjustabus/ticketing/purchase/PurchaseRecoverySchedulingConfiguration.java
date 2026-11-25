package com.metroisjustabus.ticketing.purchase;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Explicit opt-in: live payment-simulator/restart semantics need team review. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "ticketing.purchase.recovery.scheduler-enabled", havingValue = "true")
public class PurchaseRecoverySchedulingConfiguration { }
