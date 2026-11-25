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
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.metroisjustabus.ticketing.catalogue.TicketType;
import com.metroisjustabus.ticketing.catalogue.TicketTypeRepository;
import com.metroisjustabus.ticketing.purchase.IssuedTicketResult;
import com.metroisjustabus.ticketing.purchase.Purchase;
import com.metroisjustabus.ticketing.purchase.PurchaseClaimResult;
import com.metroisjustabus.ticketing.purchase.PurchaseIssuanceService;
import com.metroisjustabus.ticketing.purchase.PurchaseOperationService;
import com.metroisjustabus.ticketing.purchase.PurchaseProcessingResult;
import com.metroisjustabus.ticketing.purchase.PurchaseRepository;
import com.metroisjustabus.ticketing.purchase.PurchaseWorkflowService;
import com.metroisjustabus.ticketing.purchase.payment.PaymentGateway;
import com.metroisjustabus.ticketing.purchase.payment.PaymentOutcome;
import com.metroisjustabus.ticketing.purchase.payment.PaymentRequest;
import com.metroisjustabus.ticketing.purchase.payment.PaymentResult;
import com.metroisjustabus.ticketing.ticket.Ticket;
import com.metroisjustabus.ticketing.ticket.TicketRepository;
import com.metroisjustabus.ticketing.ticket.TicketState;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** TASK-TKP-10: real DB purchase completion and exactly-once ticket issuance. */
@Testcontainers
@SpringBootTest
@ActiveProfiles("test")
class PurchaseIssuanceIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("ticketing_db")
            .withUsername("mjb")
            .withPassword("mjb_test_password");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("DB_HOST", POSTGRES::getHost);
        registry.add("DB_PORT", () -> String.valueOf(POSTGRES.getMappedPort(5432)));
        registry.add("DB_NAME", POSTGRES::getDatabaseName);
        registry.add("DB_USER", POSTGRES::getUsername);
        registry.add("DB_PASSWORD", POSTGRES::getPassword);
    }

    @Autowired private PurchaseWorkflowService workflow;
    @Autowired private PurchaseOperationService operations;
    @Autowired private PurchaseIssuanceService issuance;
    @Autowired private PurchaseRepository purchases;
    @Autowired private TicketTypeRepository types;
    @Autowired private TicketRepository tickets;
    @Autowired private JdbcTemplate jdbc;
    @MockBean private PaymentGateway paymentGateway;

    @Test
    void purchase_ApprovedSingleJourney_CompletesAndIssuesOneUnvalidatedTicket() {
        TicketType type = type("SINGLE", 1, "PER_JOURNEY");
        UUID passenger = UUID.randomUUID();
        String key = UUID.randomUUID().toString();
        approve();

        PurchaseProcessingResult result = workflow.purchase(passenger, type.getId(), key);

        assertTrue(result.completed());
        assertTrue(result.newlyClaimed());
        assertEquals(PaymentOutcome.APPROVED, result.immediatePaymentOutcome());
        assertEquals("COMPLETED", result.purchaseStatus());
        assertEquals(TicketState.COMPRADO, result.ticketState());
        assertNotNull(result.ticketId());
        Purchase stored = purchases.findById(result.purchaseId()).orElseThrow();
        Ticket ticket = tickets.findById(result.ticketId()).orElseThrow();
        assertEquals("COMPLETED", stored.getStatus());
        assertEquals("SIM-" + stored.getPaymentOperationId(), stored.getPaymentReference());
        assertEquals(passenger, ticket.getPassengerId());
        assertEquals(type.getId(), ticket.getTicketType().getId());
        assertEquals(result.purchaseId(), ticket.getPurchase().getId());
        assertEquals(Integer.valueOf(1), ticket.getRemainingJourneys());
        assertNull(ticket.getFirstValidatedAt());
        assertNull(ticket.getExpiresAt());
        assertEquals(1, countTickets(result.purchaseId()));
        verify(paymentGateway, times(1)).authorize(any(PaymentRequest.class));
    }

    @Test
    void purchase_DailyPass_DoesNotStartValidityOnIssuance() {
        TicketType type = type("DAILY", null, "FIRST_ACCEPTED_VALIDATION");
        approve();

        PurchaseProcessingResult result = workflow.purchase(
                UUID.randomUUID(), type.getId(), UUID.randomUUID().toString());

        assertTrue(result.completed());
        Ticket ticket = tickets.findById(result.ticketId()).orElseThrow();
        assertEquals(TicketState.COMPRADO, ticket.getState());
        assertNull(ticket.getRemainingJourneys());
        assertNull(ticket.getFirstValidatedAt());
        assertNull(ticket.getExpiresAt());
        assertEquals(1, countTickets(result.purchaseId()));
    }

    @Test
    void purchase_TenJourneyType_PreservesFullConfiguredQuota() {
        TicketType type = type("TEN", 10, "PER_JOURNEY");
        approve();
        PurchaseProcessingResult result = workflow.purchase(
                UUID.randomUUID(), type.getId(), UUID.randomUUID().toString());
        Ticket ticket = tickets.findById(result.ticketId()).orElseThrow();
        assertTrue(result.completed());
        assertEquals(Integer.valueOf(10), ticket.getRemainingJourneys());
        assertNull(ticket.getFirstValidatedAt());
    }

    @Test
    void purchase_ExactReplay_DoesNotAuthorizeOrIssueAgain() {
        TicketType type = type("REPLAY", 1, "PER_JOURNEY");
        UUID passenger = UUID.randomUUID();
        String key = UUID.randomUUID().toString();
        approve();
        PurchaseProcessingResult first = workflow.purchase(passenger, type.getId(), key);
        PurchaseProcessingResult replay = workflow.purchase(passenger, type.getId(), key);

        assertFalse(replay.newlyClaimed());
        assertNull(replay.immediatePaymentOutcome());
        assertTrue(replay.completed());
        assertEquals(first.purchaseId(), replay.purchaseId());
        assertEquals(first.ticketId(), replay.ticketId());
        assertEquals(1, countTickets(first.purchaseId()));
        verify(paymentGateway, times(1)).authorize(any(PaymentRequest.class));
    }

    @Test
    void purchase_ReplayAfterCatalogueChanges_KeepsOriginalPaymentAndTicket() {
        TicketType type = type("PRICE", 1, "PER_JOURNEY");
        UUID passenger = UUID.randomUUID();
        String key = UUID.randomUUID().toString();
        approve();
        PurchaseProcessingResult first = workflow.purchase(passenger, type.getId(), key);
        jdbc.update("UPDATE ticket_types SET price_amount = ?, is_available = false WHERE id = ?",
                new BigDecimal("9.99"), type.getId());

        PurchaseProcessingResult replay = workflow.purchase(passenger, type.getId(), key);
        Purchase stored = purchases.findById(first.purchaseId()).orElseThrow();
        assertTrue(replay.completed());
        assertEquals(first.ticketId(), replay.ticketId());
        assertEquals(new BigDecimal("2.50"), stored.getAmountSnapshot());
        assertEquals(1, countTickets(first.purchaseId()));
        verify(paymentGateway, times(1)).authorize(any(PaymentRequest.class));
    }

    @Test
    void payment_Rejected_DoesNotCompleteOrIssueTicket() {
        TicketType type = type("REJECT", 1, "PER_JOURNEY");
        UUID passenger = UUID.randomUUID();
        String key = UUID.randomUUID().toString();
        when(paymentGateway.authorize(any(PaymentRequest.class))).thenReturn(PaymentResult.rejected());

        PurchaseProcessingResult first = workflow.purchase(passenger, type.getId(), key);
        PurchaseProcessingResult replay = workflow.purchase(passenger, type.getId(), key);

        assertFalse(first.completed());
        assertEquals(PaymentOutcome.REJECTED, first.immediatePaymentOutcome());
        assertNull(first.ticketId());
        assertEquals("REJECTED", purchases.findById(first.purchaseId()).orElseThrow().getStatus());
        assertFalse(replay.completed());
        assertNull(replay.immediatePaymentOutcome());
        assertEquals(0, countTickets(first.purchaseId()));
        verify(paymentGateway, times(1)).authorize(any(PaymentRequest.class));
    }

    @Test
    void payment_UnknownTimeout_DoesNotCompleteOrRetryAuthorization() {
        TicketType type = type("UNKNOWN", null, "FIRST_ACCEPTED_VALIDATION");
        UUID passenger = UUID.randomUUID();
        String key = UUID.randomUUID().toString();
        when(paymentGateway.authorize(any(PaymentRequest.class))).thenReturn(PaymentResult.unknown());

        PurchaseProcessingResult first = workflow.purchase(passenger, type.getId(), key);
        PurchaseProcessingResult replay = workflow.purchase(passenger, type.getId(), key);
        assertFalse(first.completed());
        assertEquals(PaymentOutcome.UNKNOWN, first.immediatePaymentOutcome());
        assertNull(first.ticketId());
        assertFalse(replay.completed());
        assertEquals(first.purchaseId(), replay.purchaseId());
        assertEquals(0, countTickets(first.purchaseId()));
        verify(paymentGateway, times(1)).authorize(any(PaymentRequest.class));
    }

    @Test
    void payment_GatewayFailure_PreservesPendingClaimWithoutTicket() {
        TicketType type = type("ERROR", 1, "PER_JOURNEY");
        UUID passenger = UUID.randomUUID();
        String key = UUID.randomUUID().toString();
        when(paymentGateway.authorize(any(PaymentRequest.class)))
                .thenThrow(new IllegalStateException("injected gateway communication failure"));

        assertThrows(IllegalStateException.class, () -> workflow.purchase(passenger, type.getId(), key));
        Purchase stored = purchases.findByPassengerIdAndIdempotencyKey(passenger, key).orElseThrow();
        assertEquals("PAYMENT_UNKNOWN", stored.getStatus());
        assertEquals(0, countTickets(stored.getId()));
        verify(paymentGateway, times(1)).authorize(any(PaymentRequest.class));
    }

    @Test
    void issuance_InvalidPaymentReference_RollsBackPurchaseAndTicketTogether() {
        TicketType type = type("ROLLBACK", 1, "PER_JOURNEY");
        UUID passenger = UUID.randomUUID();
        String key = UUID.randomUUID().toString();
        PurchaseClaimResult claim = operations.claim(passenger, type.getId(), key);
        // Direct finalization isolates the actual DB transaction rollback from
        // TKP-12's earlier validation/compensation of invalid payment references.
        assertThrows(RuntimeException.class, () -> issuance.finalizeApproved(
                claim.purchaseId(), claim.paymentOperationId(), "x".repeat(300)));
        Purchase stored = purchases.findById(claim.purchaseId()).orElseThrow();
        assertEquals("PENDING_PAYMENT", stored.getStatus());
        assertNull(stored.getPaymentReference());
        assertEquals(0, countTickets(stored.getId()));
        verifyNoInteractions(paymentGateway);
    }

    @Test
    void issuance_AlreadyCompleted_ReturnsTheSameTicketWithoutAnotherInsert() {
        TicketType type = type("FINALIZE_AGAIN", 1, "PER_JOURNEY");
        approve();
        PurchaseProcessingResult first = workflow.purchase(
                UUID.randomUUID(), type.getId(), UUID.randomUUID().toString());
        Purchase stored = purchases.findById(first.purchaseId()).orElseThrow();

        IssuedTicketResult again = issuance.finalizeApproved(
                stored.getId(), stored.getPaymentOperationId(), stored.getPaymentReference());
        assertEquals(first.ticketId(), again.ticketId());
        assertEquals(1, countTickets(stored.getId()));
        verify(paymentGateway, times(1)).authorize(any(PaymentRequest.class));
    }

    @Test
    void issuance_WrongPaymentOperationId_RejectsWithoutIssuing() {
        TicketType type = type("WRONG_OP", 1, "PER_JOURNEY");
        PurchaseClaimResult claim = operations.claim(
                UUID.randomUUID(), type.getId(), UUID.randomUUID().toString());

        assertThrows(IllegalArgumentException.class, () -> issuance.finalizeApproved(
                claim.purchaseId(), UUID.randomUUID(), "SIM-unknown"));
        assertEquals("PENDING_PAYMENT", purchases.findById(claim.purchaseId()).orElseThrow().getStatus());
        assertEquals(0, countTickets(claim.purchaseId()));
        verifyNoInteractions(paymentGateway);
    }

    @Test
    void payment_AuthorizationRunsOutsideDatabaseTransaction() {
        TicketType type = type("NO_DB_LOCK", 1, "PER_JOURNEY");
        when(paymentGateway.authorize(any(PaymentRequest.class))).thenAnswer(invocation -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive(),
                    "Payment boundary must be outside a database transaction");
            PaymentRequest request = invocation.getArgument(0);
            return PaymentResult.approved("SIM-" + request.operationId());
        });
        assertTrue(workflow.purchase(UUID.randomUUID(), type.getId(),
                UUID.randomUUID().toString()).completed());
    }

    @Test
    void concurrent_PendingReplay_DoesNotStartSecondPayment() throws Exception {
        TicketType type = type("CONCURRENT_REPLAY", 1, "PER_JOURNEY");
        UUID passenger = UUID.randomUUID();
        String key = UUID.randomUUID().toString();
        CountDownLatch atGateway = new CountDownLatch(1);
        CountDownLatch releaseGateway = new CountDownLatch(1);
        AtomicInteger authorizations = new AtomicInteger();
        when(paymentGateway.authorize(any(PaymentRequest.class))).thenAnswer(invocation -> {
            authorizations.incrementAndGet();
            atGateway.countDown();
            if (!releaseGateway.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("test gateway release timed out");
            }
            PaymentRequest request = invocation.getArgument(0);
            return PaymentResult.approved("SIM-" + request.operationId());
        });
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<PurchaseProcessingResult> first = executor.submit(
                    () -> workflow.purchase(passenger, type.getId(), key));
            assertTrue(atGateway.await(10, TimeUnit.SECONDS), "first request reached payment gateway");
            Future<PurchaseProcessingResult> replay = executor.submit(
                    () -> workflow.purchase(passenger, type.getId(), key));
            PurchaseProcessingResult pending = replay.get(10, TimeUnit.SECONDS);
            assertFalse(pending.newlyClaimed());
            assertFalse(pending.completed());
            assertEquals("PENDING_PAYMENT", pending.purchaseStatus());
            releaseGateway.countDown();
            PurchaseProcessingResult completed = first.get(10, TimeUnit.SECONDS);
            assertTrue(completed.completed());
            assertEquals(pending.purchaseId(), completed.purchaseId());
            assertEquals(1, countTickets(completed.purchaseId()));
            assertEquals(1, authorizations.get());
        } finally {
            releaseGateway.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void concurrent_DoubleFinalization_ReusesSingleTicket() throws Exception {
        TicketType type = type("CONCURRENT_FINAL", 1, "PER_JOURNEY");
        PurchaseClaimResult claim = operations.claim(
                UUID.randomUUID(), type.getId(), UUID.randomUUID().toString());
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<IssuedTicketResult>> futures = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                futures.add(executor.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    return issuance.finalizeApproved(claim.purchaseId(), claim.paymentOperationId(),
                            "SIM-" + claim.paymentOperationId());
                }));
            }
            start.countDown();
            IssuedTicketResult a = futures.get(0).get(10, TimeUnit.SECONDS);
            IssuedTicketResult b = futures.get(1).get(10, TimeUnit.SECONDS);
            assertEquals(a.ticketId(), b.ticketId());
            assertEquals(1, countTickets(claim.purchaseId()));
            assertEquals("COMPLETED", purchases.findById(claim.purchaseId()).orElseThrow().getStatus());
            verifyNoInteractions(paymentGateway);
        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }

    private TicketType type(String label, Integer journeyLimit, String validityPolicy) {
        return types.saveAndFlush(new TicketType("TKP10_" + label + "_"
                + UUID.randomUUID().toString().substring(0, 8),
                "TKP10 test-only: " + label, new BigDecimal("2.50"), "EUR",
                journeyLimit, validityPolicy, true));
    }

    private void approve() {
        when(paymentGateway.authorize(any(PaymentRequest.class))).thenAnswer(invocation -> {
            PaymentRequest request = invocation.getArgument(0);
            return PaymentResult.approved("SIM-" + request.operationId());
        });
    }

    private long countTickets(UUID purchaseId) {
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM tickets WHERE purchase_id = ?", Long.class, purchaseId);
        assertNotNull(count);
        return count;
    }
}
