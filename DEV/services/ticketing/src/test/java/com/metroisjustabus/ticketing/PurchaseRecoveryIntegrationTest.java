package com.metroisjustabus.ticketing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.metroisjustabus.ticketing.catalogue.TicketType;
import com.metroisjustabus.ticketing.catalogue.TicketTypeRepository;
import com.metroisjustabus.ticketing.purchase.Purchase;
import com.metroisjustabus.ticketing.purchase.PurchaseClaimResult;
import com.metroisjustabus.ticketing.purchase.PurchaseOperationService;
import com.metroisjustabus.ticketing.purchase.PurchaseRecoveryService;
import com.metroisjustabus.ticketing.purchase.PurchaseRepository;
import com.metroisjustabus.ticketing.purchase.PurchaseWorkflowService;
import com.metroisjustabus.ticketing.purchase.payment.PaymentGateway;
import com.metroisjustabus.ticketing.purchase.payment.PaymentRequest;
import com.metroisjustabus.ticketing.purchase.payment.PaymentResult;
import com.metroisjustabus.ticketing.purchase.payment.PaymentReversalOutcome;
import com.metroisjustabus.ticketing.purchase.payment.PaymentState;
import com.metroisjustabus.ticketing.purchase.payment.PaymentStatus;
import com.metroisjustabus.ticketing.ticket.TicketRepository;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** TASK-TKP-12: payment recovery against real PostgreSQL 16 and Flyway V2. */
@Testcontainers
@SpringBootTest
@ActiveProfiles("test")
class PurchaseRecoveryIntegrationTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("ticketing_db").withUsername("mjb").withPassword("mjb_test_password");

    @DynamicPropertySource
    static void postgres(DynamicPropertyRegistry registry) {
        registry.add("DB_HOST", POSTGRES::getHost);
        registry.add("DB_PORT", () -> String.valueOf(POSTGRES.getMappedPort(5432)));
        registry.add("DB_NAME", POSTGRES::getDatabaseName);
        registry.add("DB_USER", POSTGRES::getUsername);
        registry.add("DB_PASSWORD", POSTGRES::getPassword);
    }

    @Autowired PurchaseWorkflowService workflow;
    @Autowired PurchaseOperationService operations;
    @Autowired PurchaseRecoveryService recovery;
    @Autowired PurchaseRepository purchases;
    @Autowired TicketTypeRepository types;
    @Autowired TicketRepository tickets;
    @MockBean PaymentGateway gateway;

    @Test
    void payment_ExplicitRejection_PersistsTerminalWithoutTicket() {
        TicketType type = type();
        when(gateway.authorize(any(PaymentRequest.class))).thenReturn(PaymentResult.rejected());
        UUID passenger = UUID.randomUUID(); String key = UUID.randomUUID().toString();
        var result = workflow.purchase(passenger, type.getId(), key);
        assertEquals("REJECTED", result.purchaseStatus());
        assertEquals("PAYMENT_REJECTED", purchase(result.purchaseId()).getLastErrorCode());
        assertFalse(result.completed());
        assertTrue(tickets.findByPurchase_Id(result.purchaseId()).isEmpty());
        assertEquals("REJECTED", workflow.purchase(passenger, type.getId(), key).purchaseStatus());
        verify(gateway, times(1)).authorize(any(PaymentRequest.class));
    }

    @Test
    void payment_UnknownOutcome_PersistsStableIdentityAndNoTicket() {
        TicketType type = type();
        when(gateway.authorize(any(PaymentRequest.class))).thenReturn(PaymentResult.unknown());
        UUID passenger = UUID.randomUUID(); String key = UUID.randomUUID().toString();
        var first = workflow.purchase(passenger, type.getId(), key);
        UUID operationId = purchase(first.purchaseId()).getPaymentOperationId();
        var retry = workflow.purchase(passenger, type.getId(), key);
        assertEquals("PAYMENT_UNKNOWN", first.purchaseStatus());
        assertEquals("PAYMENT_UNKNOWN", retry.purchaseStatus());
        assertEquals(first.purchaseId(), retry.purchaseId());
        assertEquals(operationId, purchase(first.purchaseId()).getPaymentOperationId());
        assertTrue(tickets.findByPurchase_Id(first.purchaseId()).isEmpty());
        verify(gateway, times(1)).authorize(any(PaymentRequest.class));
    }

    @Test
    void reconciliation_LookupNotFound_KeepsUnknownAndNeverReauthorizes() {
        PurchaseClaimResult claim = pending();
        when(gateway.lookup(claim.paymentOperationId())).thenReturn(PaymentStatus.missing());
        assertTrue(recovery.reconcile(claim.purchaseId()));
        assertEquals("PAYMENT_UNKNOWN", purchase(claim.purchaseId()).getStatus());
        assertEquals("PAYMENT_UNCONFIRMED", purchase(claim.purchaseId()).getLastErrorCode());
        assertTrue(tickets.findByPurchase_Id(claim.purchaseId()).isEmpty());
        verify(gateway, times(0)).authorize(any(PaymentRequest.class));
    }

    @Test
    void reconciliation_ApprovedAfterUnknown_IssuesOneTicketWithoutSecondPayment() {
        TicketType type = type(); UUID passenger = UUID.randomUUID(); String key = UUID.randomUUID().toString();
        when(gateway.authorize(any(PaymentRequest.class))).thenReturn(PaymentResult.unknown());
        var initial = workflow.purchase(passenger, type.getId(), key);
        UUID operationId = purchase(initial.purchaseId()).getPaymentOperationId();
        when(gateway.lookup(operationId))
                .thenReturn(new PaymentStatus(PaymentState.APPROVED, "SIM-RECOVERED"));
        assertTrue(recovery.reconcile(initial.purchaseId()));
        var replay = workflow.purchase(passenger, type.getId(), key);
        assertTrue(replay.completed());
        assertEquals(initial.purchaseId(), replay.purchaseId());
        assertNotNull(replay.ticketId());
        assertEquals("SIM-RECOVERED", purchase(initial.purchaseId()).getPaymentReference());
        assertEquals(1, tickets.findByPurchase_Id(initial.purchaseId()).stream().count());
        assertFalse(recovery.reconcile(initial.purchaseId()));
        verify(gateway, times(1)).authorize(any(PaymentRequest.class));
        verify(gateway, times(1)).lookup(operationId);
    }

    @Test
    void reconciliation_RejectedAfterTimeout_DoesNotIssue() {
        TicketType type = type();
        when(gateway.authorize(any(PaymentRequest.class))).thenReturn(PaymentResult.unknown());
        var initial = workflow.purchase(UUID.randomUUID(), type.getId(), UUID.randomUUID().toString());
        when(gateway.lookup(purchase(initial.purchaseId()).getPaymentOperationId()))
                .thenReturn(new PaymentStatus(PaymentState.REJECTED, null));
        assertTrue(recovery.reconcile(initial.purchaseId()));
        assertEquals("REJECTED", purchase(initial.purchaseId()).getStatus());
        assertTrue(tickets.findByPurchase_Id(initial.purchaseId()).isEmpty());
    }

    @Test
    void reconciliation_VerifiedReversal_MarksCompensatedWithoutTicket() {
        PurchaseClaimResult claim = pending();
        when(gateway.lookup(claim.paymentOperationId()))
                .thenReturn(new PaymentStatus(PaymentState.REVERSED, "SIM-REV"));
        assertTrue(recovery.reconcile(claim.purchaseId()));
        assertEquals("COMPENSATED", purchase(claim.purchaseId()).getStatus());
        assertTrue(tickets.findByPurchase_Id(claim.purchaseId()).isEmpty());
    }

    @Test
    void reconciliation_ApprovedWithoutReference_DoesNotIssue() {
        PurchaseClaimResult claim = pending();
        when(gateway.lookup(claim.paymentOperationId()))
                .thenReturn(new PaymentStatus(PaymentState.APPROVED, null));
        assertTrue(recovery.reconcile(claim.purchaseId()));
        assertEquals("PAYMENT_UNKNOWN", purchase(claim.purchaseId()).getStatus());
        assertEquals("PAYMENT_APPROVAL_UNVERIFIABLE", purchase(claim.purchaseId()).getLastErrorCode());
        assertTrue(tickets.findByPurchase_Id(claim.purchaseId()).isEmpty());
    }

    @Test
    void reconciliation_ProviderLookupException_LeavesRecoverableState() {
        PurchaseClaimResult claim = pending();
        when(gateway.lookup(claim.paymentOperationId())).thenThrow(new IllegalStateException("network outage"));
        assertTrue(recovery.reconcile(claim.purchaseId()));
        assertEquals("PAYMENT_UNKNOWN", purchase(claim.purchaseId()).getStatus());
        assertEquals("PAYMENT_LOOKUP_FAILED", purchase(claim.purchaseId()).getLastErrorCode());
    }

    @Test
    void reconciliation_RetryBudget_PersistsAcrossCallsAndStopsAtThree() {
        PurchaseClaimResult claim = pending();
        when(gateway.lookup(claim.paymentOperationId()))
                .thenReturn(new PaymentStatus(PaymentState.UNKNOWN, null));
        for (int i = 0; i < 3; i++) assertTrue(recovery.reconcile(claim.purchaseId()));
        assertFalse(recovery.reconcile(claim.purchaseId()));
        Purchase stored = purchase(claim.purchaseId());
        assertEquals(3, stored.getRecoveryAttempts());
        assertNull(stored.getRecoveryLeaseToken());
        assertNull(stored.getRecoveryLeaseUntil());
        assertEquals("PAYMENT_UNKNOWN", stored.getStatus());
        verify(gateway, times(3)).lookup(claim.paymentOperationId());
        verify(gateway, times(0)).authorize(any(PaymentRequest.class));
    }

    @Test
    void reconciliation_LookupOccursWithoutDatabaseTransaction() {
        PurchaseClaimResult claim = pending();
        AtomicBoolean transactionAtGateway = new AtomicBoolean(true);
        when(gateway.lookup(claim.paymentOperationId())).thenAnswer(invocation -> {
            transactionAtGateway.set(TransactionSynchronizationManager.isActualTransactionActive());
            return PaymentStatus.missing();
        });
        assertTrue(recovery.reconcile(claim.purchaseId()));
        assertFalse(transactionAtGateway.get());
    }

    @Test
    void saga_IssuanceRejectedReference_ReversalConfirmedNoTicket() {
        TicketType type = type();
        when(gateway.authorize(any(PaymentRequest.class)))
                .thenReturn(PaymentResult.approved("x".repeat(300)));
        when(gateway.reverse(any(UUID.class))).thenReturn(PaymentReversalOutcome.REVERSED);
        UUID passenger = UUID.randomUUID(); String key = UUID.randomUUID().toString();
        assertThrows(RuntimeException.class, () -> workflow.purchase(passenger, type.getId(), key));
        Purchase stored = purchases.findByPassengerIdAndIdempotencyKey(passenger, key).orElseThrow();
        assertEquals("COMPENSATED", stored.getStatus());
        assertTrue(tickets.findByPurchase_Id(stored.getId()).isEmpty());
        verify(gateway, times(1)).reverse(stored.getPaymentOperationId());
    }

    @Test
    void saga_FailedReversal_KeepsPendingUntilVerifiedThenCompensates() {
        TicketType type = type();
        when(gateway.authorize(any(PaymentRequest.class)))
                .thenReturn(PaymentResult.approved("x".repeat(300)));
        when(gateway.reverse(any(UUID.class)))
                .thenThrow(new IllegalStateException("provider unreachable"))
                .thenReturn(PaymentReversalOutcome.ALREADY_REVERSED);
        UUID passenger = UUID.randomUUID(); String key = UUID.randomUUID().toString();
        assertThrows(RuntimeException.class, () -> workflow.purchase(passenger, type.getId(), key));
        Purchase stored = purchases.findByPassengerIdAndIdempotencyKey(passenger, key).orElseThrow();
        assertEquals("COMPENSATION_PENDING", stored.getStatus());
        when(gateway.lookup(stored.getPaymentOperationId()))
                .thenReturn(new PaymentStatus(PaymentState.APPROVED, "SIM-REF"));
        assertTrue(recovery.reconcile(stored.getId()));
        assertEquals("COMPENSATED", purchase(stored.getId()).getStatus());
        assertEquals(0, tickets.findByPurchase_Id(stored.getId()).stream().count());
        verify(gateway, times(2)).reverse(stored.getPaymentOperationId());
        verify(gateway, times(1)).authorize(any(PaymentRequest.class));
    }

    @Test
    void saga_UnverifiableReversal_RemainsPendingAndDoesNotInventRefund() {
        TicketType type = type();
        when(gateway.authorize(any(PaymentRequest.class)))
                .thenReturn(PaymentResult.approved("x".repeat(300)));
        when(gateway.reverse(any(UUID.class))).thenReturn(PaymentReversalOutcome.NOT_FOUND);
        UUID passenger = UUID.randomUUID(); String key = UUID.randomUUID().toString();
        assertThrows(RuntimeException.class, () -> workflow.purchase(passenger, type.getId(), key));
        Purchase stored = purchases.findByPassengerIdAndIdempotencyKey(passenger, key).orElseThrow();
        assertEquals("COMPENSATION_PENDING", stored.getStatus());
        when(gateway.lookup(stored.getPaymentOperationId())).thenReturn(PaymentStatus.missing());
        assertTrue(recovery.reconcile(stored.getId()));
        assertEquals("COMPENSATION_PENDING", purchase(stored.getId()).getStatus());
        assertTrue(tickets.findByPurchase_Id(stored.getId()).isEmpty());
    }

    @Test
    void reconciliation_ConcurrentWorkers_OneLeaseOneLookup() throws Exception {
        PurchaseClaimResult claim = pending();
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        when(gateway.lookup(claim.paymentOperationId())).thenAnswer(invocation -> {
            entered.countDown();
            if (!release.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("test timeout");
            return PaymentStatus.missing();
        });
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            Future<Boolean> first = executor.submit(() -> recovery.reconcile(claim.purchaseId()));
            assertTrue(entered.await(10, TimeUnit.SECONDS));
            assertFalse(recovery.reconcile(claim.purchaseId()), "other worker owns the lease");
            release.countDown();
            assertTrue(first.get(10, TimeUnit.SECONDS));
            assertEquals(1, purchase(claim.purchaseId()).getRecoveryAttempts());
            verify(gateway, times(1)).lookup(claim.paymentOperationId());
        } finally {
            release.countDown();
            executor.shutdownNow();
        }
    }

    private TicketType type() {
        return types.saveAndFlush(new TicketType("TKP12_" + UUID.randomUUID().toString().replace("-", ""),
                "TKP12 test fare", new BigDecimal("3.25"), "EUR", 1,
                "PER_JOURNEY", true));
    }

    private PurchaseClaimResult pending() {
        TicketType type = type();
        return operations.claim(UUID.randomUUID(), type.getId(), UUID.randomUUID().toString());
    }

    private Purchase purchase(UUID id) { return purchases.findById(id).orElseThrow(); }
}
