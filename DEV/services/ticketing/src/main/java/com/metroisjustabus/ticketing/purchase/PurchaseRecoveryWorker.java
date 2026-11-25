package com.metroisjustabus.ticketing.purchase;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Optional bounded background reconciliation; never calls authorize(). */
@Component
@ConditionalOnProperty(name = "ticketing.purchase.recovery.scheduler-enabled", havingValue = "true")
public class PurchaseRecoveryWorker {
    private final PurchaseRecoveryService recovery;

    public PurchaseRecoveryWorker(PurchaseRecoveryService recovery) {
        this.recovery = recovery;
    }

    @Scheduled(fixedDelayString = "${ticketing.purchase.recovery.interval-ms:30000}")
    public void scan() {
        recovery.reconcileDue(20, 30);
    }
}
