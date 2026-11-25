package com.metroisjustabus.ticketing;

import com.metroisjustabus.ticketing.purchase.payment.*;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.junit.jupiter.api.Assertions.*;

class SimulatedPaymentGatewayTest {
    private static PaymentRequest request(UUID id) {
        return new PaymentRequest(id, new BigDecimal("3.00"), "EUR", "trace-123");
    }

    @Test
    void payment_ApprovedMode_ReturnsStableReferenceAndConfirmedLookup() {
        PaymentGateway gateway = new SimulatedPaymentGateway(SimulatorMode.APPROVE, 0);
        PaymentRequest request = request(UUID.randomUUID());
        PaymentResult result = gateway.authorize(request);
        assertEquals(PaymentOutcome.APPROVED, result.outcome());
        assertEquals("SIM-" + request.operationId(), result.reference());
        assertEquals(PaymentState.APPROVED, gateway.lookup(request.operationId()).state());
        assertEquals(result.reference(), gateway.lookup(request.operationId()).reference());
    }

    @Test
    void payment_RejectedMode_DoesNotReportApproval() {
        PaymentGateway gateway = new SimulatedPaymentGateway(SimulatorMode.REJECT, 0);
        PaymentRequest request = request(UUID.randomUUID());
        assertEquals(PaymentOutcome.REJECTED, gateway.authorize(request).outcome());
        assertEquals(PaymentState.REJECTED, gateway.lookup(request.operationId()).state());
        assertNull(gateway.lookup(request.operationId()).reference());
    }

    @Test
    void payment_TimeoutAfterApproval_RequiresExplicitReconciliation() {
        PaymentGateway gateway = new SimulatedPaymentGateway(SimulatorMode.TIMEOUT_AFTER_APPROVAL, 0);
        PaymentRequest request = request(UUID.randomUUID());
        assertEquals(PaymentOutcome.UNKNOWN, gateway.authorize(request).outcome());
        assertEquals(PaymentState.APPROVED, gateway.lookup(request.operationId()).state());
        assertNotNull(gateway.lookup(request.operationId()).reference());
    }

    @Test
    void payment_TimeoutBeforeProcessing_RemainsUnconfirmed() {
        PaymentGateway gateway = new SimulatedPaymentGateway(SimulatorMode.TIMEOUT_BEFORE_PROCESSING, 0);
        PaymentRequest request = request(UUID.randomUUID());
        assertEquals(PaymentOutcome.UNKNOWN, gateway.authorize(request).outcome());
        assertEquals(PaymentState.UNKNOWN, gateway.lookup(request.operationId()).state());
        assertNull(gateway.lookup(request.operationId()).reference());
    }

    @Test
    void payment_RetrySameOperation_ReturnsSameResultAndReference() {
        PaymentGateway gateway = new SimulatedPaymentGateway(SimulatorMode.APPROVE, 0);
        PaymentRequest request = request(UUID.randomUUID());
        assertEquals(gateway.authorize(request), gateway.authorize(request));
        assertEquals(PaymentState.APPROVED, gateway.lookup(request.operationId()).state());
    }

    @Test
    void payment_RetryAfterAmbiguousResponse_DoesNotCreateSecondEffect() {
        PaymentGateway gateway = new SimulatedPaymentGateway(SimulatorMode.TIMEOUT_AFTER_APPROVAL, 0);
        PaymentRequest request = request(UUID.randomUUID());
        assertEquals(PaymentOutcome.UNKNOWN, gateway.authorize(request).outcome());
        assertEquals(PaymentOutcome.UNKNOWN, gateway.authorize(request).outcome());
        assertEquals("SIM-" + request.operationId(), gateway.lookup(request.operationId()).reference());
    }

    @Test
    void payment_ReusedOperationWithChangedAmount_IsRejected() {
        PaymentGateway gateway = new SimulatedPaymentGateway(SimulatorMode.APPROVE, 0);
        UUID id = UUID.randomUUID();
        gateway.authorize(request(id));
        assertThrows(IllegalArgumentException.class, () -> gateway.authorize(
                new PaymentRequest(id, new BigDecimal("5.00"), "EUR", "trace-456")));
        assertEquals(PaymentState.APPROVED, gateway.lookup(id).state());
    }

    @Test
    void payment_ReusedOperationWithChangedCurrency_IsRejected() {
        PaymentGateway gateway = new SimulatedPaymentGateway(SimulatorMode.APPROVE, 0);
        UUID id = UUID.randomUUID();
        gateway.authorize(request(id));
        assertThrows(IllegalArgumentException.class, () -> gateway.authorize(
                new PaymentRequest(id, new BigDecimal("3.00"), "USD", "trace-456")));
    }

    @Test
    void payment_ApprovedReversal_IsIdempotent() {
        PaymentGateway gateway = new SimulatedPaymentGateway(SimulatorMode.APPROVE, 0);
        UUID id = UUID.randomUUID();
        gateway.authorize(request(id));
        assertEquals(PaymentReversalOutcome.REVERSED, gateway.reverse(id));
        assertEquals(PaymentReversalOutcome.ALREADY_REVERSED, gateway.reverse(id));
        assertEquals(PaymentState.REVERSED, gateway.lookup(id).state());
    }

    @Test
    void payment_RejectedOrUnknownReversal_DoesNotInventCompensation() {
        PaymentGateway rejected = new SimulatedPaymentGateway(SimulatorMode.REJECT, 0);
        PaymentGateway ambiguous = new SimulatedPaymentGateway(SimulatorMode.TIMEOUT_BEFORE_PROCESSING, 0);
        UUID a = UUID.randomUUID(); UUID b = UUID.randomUUID();
        rejected.authorize(request(a)); ambiguous.authorize(request(b));
        assertEquals(PaymentReversalOutcome.NOT_REVERSIBLE, rejected.reverse(a));
        assertEquals(PaymentReversalOutcome.NOT_REVERSIBLE, ambiguous.reverse(b));
    }

    @Test
    void payment_AuthorizeAfterReversal_DoesNotReapprove() {
        PaymentGateway gateway = new SimulatedPaymentGateway(SimulatorMode.APPROVE, 0);
        PaymentRequest request = request(UUID.randomUUID());
        gateway.authorize(request);
        gateway.reverse(request.operationId());
        assertEquals(PaymentOutcome.UNKNOWN, gateway.authorize(request).outcome());
        assertEquals(PaymentState.REVERSED, gateway.lookup(request.operationId()).state());
    }

    @Test
    void payment_MissingOperation_DoesNotPretendToBeReversed() {
        PaymentGateway gateway = new SimulatedPaymentGateway(SimulatorMode.APPROVE, 0);
        UUID id = UUID.randomUUID();
        assertEquals(PaymentState.NOT_FOUND, gateway.lookup(id).state());
        assertEquals(PaymentReversalOutcome.NOT_FOUND, gateway.reverse(id));
    }

    @Test
    void payment_InvalidPriceCurrencyAndIdentity_AreRejected() {
        UUID id = UUID.randomUUID();
        assertThrows(NullPointerException.class,
                () -> new PaymentRequest(null, BigDecimal.ONE, "EUR", null));
        assertThrows(IllegalArgumentException.class,
                () -> new PaymentRequest(id, BigDecimal.ZERO, "EUR", null));
        assertThrows(IllegalArgumentException.class,
                () -> new PaymentRequest(id, new BigDecimal("3.001"), "EUR", null));
        assertThrows(IllegalArgumentException.class,
                () -> new PaymentRequest(id, BigDecimal.ONE, "eur", null));
        assertThrows(IllegalArgumentException.class,
                () -> new PaymentRequest(id, BigDecimal.ONE, "EUR", " "));
        assertThrows(IllegalArgumentException.class,
                () -> new SimulatedPaymentGateway(SimulatorMode.APPROVE, -1));
    }

    @Test
    void payment_ConcurrentSameOperation_DoesNotChangePaymentIdentity() throws Exception {
        PaymentGateway gateway = new SimulatedPaymentGateway(SimulatorMode.APPROVE, 0);
        PaymentRequest request = request(UUID.randomUUID());
        CountDownLatch gate = new CountDownLatch(1);
        try (ExecutorService workers = Executors.newFixedThreadPool(8)) {
            @SuppressWarnings("unchecked")
            Future<PaymentResult>[] futures = new Future[8];
            for (int i = 0; i < futures.length; i++) {
                futures[i] = workers.submit(() -> { gate.await(); return gateway.authorize(request); });
            }
            gate.countDown();
            PaymentResult expected = futures[0].get();
            for (Future<PaymentResult> future : futures) {
                assertEquals(expected, future.get());
            }
            assertEquals(PaymentState.APPROVED, gateway.lookup(request.operationId()).state());
        }
    }

    @Test
    void payment_SpringConfiguredMode_ControlsAdapterWithoutClientInput() {
        new ApplicationContextRunner()
                .withUserConfiguration(SimulatedPaymentGateway.class)
                .withPropertyValues("ticketing.payment.simulator.mode=TIMEOUT_AFTER_APPROVAL",
                        "ticketing.payment.simulator.latency-ms=0")
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    PaymentGateway gateway = context.getBean(PaymentGateway.class);
                    PaymentRequest request = request(UUID.randomUUID());
                    assertEquals(PaymentOutcome.UNKNOWN, gateway.authorize(request).outcome());
                    assertEquals(PaymentState.APPROVED, gateway.lookup(request.operationId()).state());
                });
    }
}
