package com.metroisjustabus.ticketing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.metroisjustabus.ticketing.catalogue.TicketType;
import com.metroisjustabus.ticketing.catalogue.TicketTypeRepository;
import com.metroisjustabus.ticketing.purchase.Purchase;
import com.metroisjustabus.ticketing.purchase.PurchaseRecoveryService;
import com.metroisjustabus.ticketing.purchase.PurchaseRepository;
import com.metroisjustabus.ticketing.purchase.PurchaseWorkflowService;
import com.metroisjustabus.ticketing.purchase.payment.PaymentGateway;
import com.metroisjustabus.ticketing.purchase.payment.PaymentState;
import com.metroisjustabus.ticketing.ticket.TicketRepository;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Real in-process gateway, real PostgreSQL; only controlled fault mode differs. */
@Testcontainers
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "ticketing.payment.simulator.mode=TIMEOUT_AFTER_APPROVAL")
class PaymentAfterApprovalRecoveryIntegrationTest {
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

    @Autowired TicketTypeRepository types;
    @Autowired PurchaseWorkflowService workflow;
    @Autowired PurchaseRecoveryService recovery;
    @Autowired PurchaseRepository purchases;
    @Autowired TicketRepository tickets;
    @Autowired PaymentGateway gateway;

    @Test
    void simulator_TimeoutAfterApproval_ReconciliationCreatesExactlyOneTicket() {
        TicketType type = type(); UUID passenger = UUID.randomUUID(); String key = UUID.randomUUID().toString();
        var first = workflow.purchase(passenger, type.getId(), key);
        assertEquals("PAYMENT_UNKNOWN", first.purchaseStatus());
        assertFalse(first.completed());
        Purchase purchase = purchases.findById(first.purchaseId()).orElseThrow();
        assertEquals(PaymentState.APPROVED, gateway.lookup(purchase.getPaymentOperationId()).state());
        assertTrue(recovery.reconcile(first.purchaseId()));
        var replay = workflow.purchase(passenger, type.getId(), key);
        assertTrue(replay.completed());
        assertNotNull(replay.ticketId());
        assertEquals(first.purchaseId(), replay.purchaseId());
        assertEquals(1, tickets.findByPurchase_Id(first.purchaseId()).stream().count());
        assertFalse(recovery.reconcile(first.purchaseId()));
    }

    @Test
    void simulator_ApprovedAfterTimeout_PreservesPaymentIdentityAndReference() {
        TicketType type = type(); UUID passenger = UUID.randomUUID(); String key = UUID.randomUUID().toString();
        var first = workflow.purchase(passenger, type.getId(), key);
        UUID providerId = purchases.findById(first.purchaseId()).orElseThrow().getPaymentOperationId();
        recovery.reconcile(first.purchaseId());
        Purchase finalPurchase = purchases.findById(first.purchaseId()).orElseThrow();
        assertEquals("COMPLETED", finalPurchase.getStatus());
        assertEquals(providerId, finalPurchase.getPaymentOperationId());
        assertEquals("SIM-" + providerId, finalPurchase.getPaymentReference());
        assertEquals(1, tickets.findByPurchase_Id(first.purchaseId()).stream().count());
    }

    private TicketType type() {
        return types.saveAndFlush(new TicketType(
                "TKP12_A_" + UUID.randomUUID().toString().substring(0, 20),
                "Recoverable timeout fixture", new BigDecimal("3.25"), "EUR", 1,
                "PER_JOURNEY", true));
    }
}
