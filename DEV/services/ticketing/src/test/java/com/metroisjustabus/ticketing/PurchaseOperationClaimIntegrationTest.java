package com.metroisjustabus.ticketing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;

import com.metroisjustabus.ticketing.catalogue.TicketType;
import com.metroisjustabus.ticketing.catalogue.TicketTypeRepository;
import com.metroisjustabus.ticketing.catalogue.TicketTypeUnavailableException;
import com.metroisjustabus.ticketing.purchase.IdempotencyPayloadMismatchException;
import com.metroisjustabus.ticketing.purchase.Purchase;
import com.metroisjustabus.ticketing.purchase.PurchaseClaimResult;
import com.metroisjustabus.ticketing.purchase.PurchaseOperationService;
import com.metroisjustabus.ticketing.purchase.PurchaseRepository;
import com.metroisjustabus.ticketing.purchase.PurchaseRequestFingerprint;
import com.metroisjustabus.ticketing.purchase.payment.PaymentGateway;
import com.metroisjustabus.ticketing.ticket.Ticket;
import com.metroisjustabus.ticketing.ticket.TicketRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** TASK-TKP-09: real PostgreSQL 16 claim semantics, including concurrent requests. */
@Testcontainers
@SpringBootTest
@ActiveProfiles("test")
class PurchaseOperationClaimIntegrationTest {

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

    @Autowired private PurchaseOperationService operations;
    @Autowired private PurchaseRepository purchases;
    @Autowired private TicketTypeRepository types;
    @Autowired private TicketRepository tickets;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager transactionManager;

    // The claim must not authorize or retry payment. TKP-10 owns that boundary.
    @MockBean private PaymentGateway paymentGateway;

    @Test
    void firstClaim_PersistsPendingOperationWithStablePaymentIdentityAndPriceSnapshot() {
        TicketType type = type("CLAIM_FIRST");
        UUID passenger = UUID.randomUUID();
        String key = "opaque-" + UUID.randomUUID();

        PurchaseClaimResult result = operations.claim(passenger, type.getId(), key);

        assertTrue(result.newlyClaimed());
        assertTrue(result.mayInitiatePayment());
        assertEquals(passenger, result.passengerId());
        assertEquals(type.getId(), result.ticketTypeId());
        assertEquals("PENDING_PAYMENT", result.status());
        assertEquals(new BigDecimal("2.50"), result.amountSnapshot());
        assertEquals("EUR", result.currencySnapshot());
        assertEquals(PurchaseRequestFingerprint.forTicketType(type.getId()), result.requestFingerprint());
        assertEquals(64, result.requestFingerprint().length());
        assertNotNull(result.paymentOperationId());

        Purchase db = purchases.findByPassengerIdAndIdempotencyKey(passenger, key).orElseThrow();
        assertEquals(result.purchaseId(), db.getId());
        assertEquals(result.paymentOperationId(), db.getPaymentOperationId());
        assertEquals(result.requestFingerprint(), db.getRequestFingerprint());
        assertNotNull(db.getCreatedAt());
        assertEquals(1, countPurchases(passenger, key));
        verifyNoInteractions(paymentGateway);
    }

    @Test
    void exactReplay_ReturnsSameDurableClaimAndNeverGrantsSecondPaymentDispatch() {
        TicketType type = type("CLAIM_REPLAY");
        UUID passenger = UUID.randomUUID();
        String key = UUID.randomUUID().toString();

        PurchaseClaimResult first = operations.claim(passenger, type.getId(), key);
        PurchaseClaimResult replay = operations.claim(passenger, type.getId(), key);

        assertTrue(first.newlyClaimed());
        assertFalse(replay.newlyClaimed());
        assertFalse(replay.mayInitiatePayment());
        assertEquals(first.purchaseId(), replay.purchaseId());
        assertEquals(first.paymentOperationId(), replay.paymentOperationId());
        assertEquals(first.amountSnapshot(), replay.amountSnapshot());
        assertEquals(1, countPurchases(passenger, key));
        verifyNoInteractions(paymentGateway);
    }

    @Test
    void samePassengerAndKeyWithDifferentType_RejectsBeforeAnyNewPurchaseOrPayment() {
        TicketType firstType = type("CLAIM_MISMATCH_A");
        TicketType otherType = type("CLAIM_MISMATCH_B");
        UUID passenger = UUID.randomUUID();
        String key = UUID.randomUUID().toString();
        PurchaseClaimResult first = operations.claim(passenger, firstType.getId(), key);

        assertThrows(IdempotencyPayloadMismatchException.class,
                () -> operations.claim(passenger, otherType.getId(), key));

        assertEquals(first.purchaseId(), purchases.findByPassengerIdAndIdempotencyKey(passenger, key)
                .orElseThrow().getId());
        assertEquals(1, countPurchases(passenger, key));
        verifyNoInteractions(paymentGateway);
    }

    @Test
    void sameOpaqueKeyForDifferentPassengers_IsIndependent() {
        TicketType type = type("CLAIM_PASSENGERS");
        String key = "shared-opaque-" + UUID.randomUUID();
        UUID passengerA = UUID.randomUUID();
        UUID passengerB = UUID.randomUUID();
        PurchaseClaimResult a = operations.claim(passengerA, type.getId(), key);
        PurchaseClaimResult b = operations.claim(passengerB, type.getId(), key);

        assertTrue(a.newlyClaimed());
        assertTrue(b.newlyClaimed());
        assertNotEquals(a.purchaseId(), b.purchaseId());
        assertNotEquals(a.paymentOperationId(), b.paymentOperationId());
        assertEquals(1, countPurchases(passengerA, key));
        assertEquals(1, countPurchases(passengerB, key));
        verifyNoInteractions(paymentGateway);
    }

    @Test
    void replay_AfterCataloguePriceOrAvailabilityChanges_PreservesOriginalSnapshots() {
        TicketType type = type("CLAIM_PRICE_CHANGE");
        UUID passenger = UUID.randomUUID();
        String key = UUID.randomUUID().toString();
        PurchaseClaimResult first = operations.claim(passenger, type.getId(), key);

        jdbc.update("UPDATE ticket_types SET price_amount = ?, is_available = false WHERE id = ?",
                new BigDecimal("9.99"), type.getId());
        PurchaseClaimResult replay = operations.claim(passenger, type.getId(), key);

        assertFalse(replay.newlyClaimed());
        assertEquals(first.purchaseId(), replay.purchaseId());
        assertEquals(first.paymentOperationId(), replay.paymentOperationId());
        assertEquals(new BigDecimal("2.50"), replay.amountSnapshot());
        assertEquals("EUR", replay.currencySnapshot());
        assertEquals(1, countPurchases(passenger, key));
    }

    @Test
    void replay_AfterPurchaseStatusChanges_ReturnsSameStateWithoutResettingToPending() {
        TicketType type = type("CLAIM_STATE_CHANGE");
        UUID passenger = UUID.randomUUID();
        String key = UUID.randomUUID().toString();
        PurchaseClaimResult first = operations.claim(passenger, type.getId(), key);
        jdbc.update("UPDATE purchases SET status = 'COMPLETED', payment_reference = 'sim-ref' WHERE id = ?",
                first.purchaseId());

        PurchaseClaimResult replay = operations.claim(passenger, type.getId(), key);

        assertEquals("COMPLETED", replay.status());
        assertFalse(replay.mayInitiatePayment());
        assertEquals(first.paymentOperationId(), replay.paymentOperationId());
        assertEquals(1, countPurchases(passenger, key));
    }

    @Test
    void unconfiguredOrUnavailableTicketType_CannotCreateNewClaim() {
        TicketType type = type("CLAIM_UNAVAILABLE");
        jdbc.update("UPDATE ticket_types SET is_available = false WHERE id = ?", type.getId());
        UUID passenger = UUID.randomUUID();
        String key = UUID.randomUUID().toString();

        // TASK-TKP-11 introduced a dedicated domain exception for unavailable
        // ticket types so the purchase HTTP endpoint can return 404.
        assertThrows(TicketTypeUnavailableException.class,
                () -> operations.claim(passenger, type.getId(), key));
        assertThrows(TicketTypeUnavailableException.class,
                () -> operations.claim(passenger, UUID.randomUUID(), key));
        assertEquals(0, countPurchases(passenger, key));
        verifyNoInteractions(paymentGateway);
    }

    @Test
    void missingOrInvalidIdentityKeyOrType_CannotCreateClaim() {
        TicketType type = type("CLAIM_INPUT_VALIDATION");
        UUID passenger = UUID.randomUUID();
        assertThrows(NullPointerException.class,
                () -> operations.claim(null, type.getId(), "key"));
        assertThrows(NullPointerException.class,
                () -> operations.claim(passenger, null, "key"));
        assertThrows(IllegalArgumentException.class,
                () -> operations.claim(passenger, type.getId(), null));
        assertThrows(IllegalArgumentException.class,
                () -> operations.claim(passenger, type.getId(), "   "));
        assertThrows(IllegalArgumentException.class,
                () -> operations.claim(passenger, type.getId(), "x".repeat(256)));
        assertEquals(0, countPurchases(passenger, "key"));
        verifyNoInteractions(paymentGateway);
    }

    @Test
    void keyIsOpaque_NoTrimmingOrUnintendedIdentityNormalization() {
        TicketType type = type("CLAIM_OPAQUE_KEY");
        UUID passenger = UUID.randomUUID();
        PurchaseClaimResult withSpaces = operations.claim(passenger, type.getId(), " key ");
        PurchaseClaimResult withoutSpaces = operations.claim(passenger, type.getId(), "key");
        assertNotEquals(withSpaces.purchaseId(), withoutSpaces.purchaseId());
        assertEquals(1, countPurchases(passenger, " key "));
        assertEquals(1, countPurchases(passenger, "key"));
    }

    @Test
    void concurrentExactRetries_OnlyOneClaimWinsAndAllSharePaymentIdentity() throws Exception {
        TicketType type = type("CLAIM_CONCURRENT_SAME");
        UUID passenger = UUID.randomUUID();
        String key = UUID.randomUUID().toString();
        int parallelism = 8;
        ExecutorService executor = Executors.newFixedThreadPool(parallelism);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<PurchaseClaimResult>> futures = new ArrayList<>();
            for (int i = 0; i < parallelism; i++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return operations.claim(passenger, type.getId(), key);
                }));
            }
            start.countDown();
            List<PurchaseClaimResult> results = new ArrayList<>();
            for (Future<PurchaseClaimResult> future : futures) {
                results.add(future.get(30, TimeUnit.SECONDS));
            }
            assertEquals(1, results.stream().filter(PurchaseClaimResult::newlyClaimed).count());
            assertEquals(1, results.stream().map(PurchaseClaimResult::purchaseId).distinct().count());
            assertEquals(1, results.stream().map(PurchaseClaimResult::paymentOperationId).distinct().count());
            assertEquals(1, countPurchases(passenger, key));
            assertEquals(0, jdbc.queryForObject(
                    "SELECT count(*) FROM tickets WHERE passenger_id = ?", Integer.class, passenger).intValue());
            verifyNoInteractions(paymentGateway);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void concurrentDifferentPayloadsForSameKey_OneWinsOtherIsMismatch() throws Exception {
        TicketType typeA = type("CLAIM_CONCURRENT_A");
        TicketType typeB = type("CLAIM_CONCURRENT_B");
        UUID passenger = UUID.randomUUID();
        String key = UUID.randomUUID().toString();
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Callable<Object> callA = () -> attemptClaimAfter(start, passenger, typeA.getId(), key);
            Callable<Object> callB = () -> attemptClaimAfter(start, passenger, typeB.getId(), key);
            Future<Object> a = executor.submit(callA);
            Future<Object> b = executor.submit(callB);
            start.countDown();
            Object resultA = a.get(30, TimeUnit.SECONDS);
            Object resultB = b.get(30, TimeUnit.SECONDS);
            assertTrue((resultA instanceof PurchaseClaimResult && resultB instanceof IdempotencyPayloadMismatchException)
                    || (resultB instanceof PurchaseClaimResult && resultA instanceof IdempotencyPayloadMismatchException));
            assertEquals(1, countPurchases(passenger, key));
            verifyNoInteractions(paymentGateway);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void concurrentTicketIssuance_ExistingDatabaseConstraintPermitsAtMostOneTicket() throws Exception {
        TicketType type = type("CLAIM_CONCURRENT_TICKETS");
        UUID passenger = UUID.randomUUID();
        PurchaseClaimResult claim = operations.claim(passenger, type.getId(), UUID.randomUUID().toString());
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Callable<Boolean> issue = () -> {
                start.await();
                try {
                    transaction.execute(status -> {
                        Purchase purchase = purchases.findById(claim.purchaseId()).orElseThrow();
                        TicketType ticketType = types.findById(type.getId()).orElseThrow();
                        tickets.saveAndFlush(new Ticket(purchase, ticketType, passenger, 1));
                        return null;
                    });
                    return true;
                } catch (DataIntegrityViolationException duplicate) {
                    // Database UNIQUE(purchase_id) enforces the single-ticket boundary.
                    return false;
                }
            };
            Future<Boolean> a = executor.submit(issue);
            Future<Boolean> b = executor.submit(issue);
            start.countDown();
            int issued = (a.get(30, TimeUnit.SECONDS) ? 1 : 0)
                    + (b.get(30, TimeUnit.SECONDS) ? 1 : 0);
            assertEquals(1, issued);
            assertEquals(1, jdbc.queryForObject(
                    "SELECT count(*) FROM tickets WHERE purchase_id = ?", Integer.class, claim.purchaseId()).intValue());
        } finally {
            executor.shutdownNow();
        }
    }

    private Object attemptClaimAfter(CountDownLatch start, UUID passenger, UUID ticketTypeId,
                                     String idempotencyKey) throws InterruptedException {
        start.await();
        try {
            return operations.claim(passenger, ticketTypeId, idempotencyKey);
        } catch (IdempotencyPayloadMismatchException mismatch) {
            return mismatch;
        }
    }

    private TicketType type(String label) {
        return types.saveAndFlush(new TicketType(
                label + "_" + UUID.randomUUID().toString().substring(0, 8),
                "Synthetic test type", new BigDecimal("2.50"), "EUR",
                1, "PER_JOURNEY", true));
    }

    private int countPurchases(UUID passenger, String key) {
        Integer count = jdbc.queryForObject(
                "SELECT count(*) FROM purchases WHERE passenger_id = ? AND idempotency_key = ?",
                Integer.class, passenger, key);
        return count == null ? 0 : count;
    }
}
