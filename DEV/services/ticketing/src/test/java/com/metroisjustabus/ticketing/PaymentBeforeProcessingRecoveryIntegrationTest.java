package com.metroisjustabus.ticketing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.metroisjustabus.ticketing.catalogue.TicketType;
import com.metroisjustabus.ticketing.catalogue.TicketTypeRepository;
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

@Testcontainers
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "ticketing.payment.simulator.mode=TIMEOUT_BEFORE_PROCESSING")
class PaymentBeforeProcessingRecoveryIntegrationTest {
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
    void simulator_TimeoutBeforeProcessing_RemainsUncertainWithoutIssuance() {
        TicketType type = types.saveAndFlush(new TicketType(
                "TKP12_B_" + UUID.randomUUID().toString().substring(0, 20),
                "Unprocessed timeout fixture", new BigDecimal("3.25"), "EUR", 1,
                "PER_JOURNEY", true));
        UUID passenger = UUID.randomUUID(); String key = UUID.randomUUID().toString();
        var initial = workflow.purchase(passenger, type.getId(), key);
        var purchase = purchases.findById(initial.purchaseId()).orElseThrow();
        assertEquals(PaymentState.UNKNOWN, gateway.lookup(purchase.getPaymentOperationId()).state());
        assertTrue(recovery.reconcile(initial.purchaseId()));
        assertEquals("PAYMENT_UNKNOWN", purchases.findById(initial.purchaseId()).orElseThrow().getStatus());
        assertFalse(workflow.purchase(passenger, type.getId(), key).completed());
        assertTrue(tickets.findByPurchase_Id(initial.purchaseId()).isEmpty());
    }
}
