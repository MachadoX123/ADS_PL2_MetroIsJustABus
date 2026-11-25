package com.metroisjustabus.ticketing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.metroisjustabus.ticketing.catalogue.TicketType;
import com.metroisjustabus.ticketing.catalogue.TicketTypeRepository;
import com.metroisjustabus.ticketing.purchase.Purchase;
import com.metroisjustabus.ticketing.purchase.PurchaseProcessingResult;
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

/** TASK-TKP-10: real in-process PaymentGateway + Spring + PostgreSQL, no HTTP controller yet. */
@Testcontainers
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "ticketing.payment.simulator.mode=APPROVE")
class PurchaseWorkflowSimulatorIntegrationTest {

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
    @Autowired private PurchaseRepository purchases;
    @Autowired private TicketRepository tickets;
    @Autowired private TicketTypeRepository types;
    @Autowired private PaymentGateway paymentGateway;

    @Test
    void simulator_ApprovedPayment_ResultsInCompletedPurchaseAndPersistedTicket() {
        TicketType type = fixture("SINGLE", 1);
        PurchaseProcessingResult result = workflow.purchase(
                UUID.randomUUID(), type.getId(), UUID.randomUUID().toString());

        assertTrue(result.completed());
        assertNotNull(result.ticketId());
        assertEquals(1L, tickets.findByPurchase_Id(result.purchaseId()).stream().count());
        Purchase purchase = purchases.findById(result.purchaseId()).orElseThrow();
        assertEquals("COMPLETED", purchase.getStatus());
        assertEquals(PaymentState.APPROVED,
                paymentGateway.lookup(purchase.getPaymentOperationId()).state());
        assertEquals(purchase.getPaymentReference(),
                paymentGateway.lookup(purchase.getPaymentOperationId()).reference());
    }

    @Test
    void simulator_ApprovedPurchaseReplay_ReusesOriginalTicketAndPaymentOperation() {
        TicketType type = fixture("REPLAY", 1);
        UUID passenger = UUID.randomUUID();
        String key = UUID.randomUUID().toString();
        PurchaseProcessingResult first = workflow.purchase(passenger, type.getId(), key);
        PurchaseProcessingResult again = workflow.purchase(passenger, type.getId(), key);

        assertTrue(first.completed());
        assertTrue(again.completed());
        assertEquals(first.purchaseId(), again.purchaseId());
        assertEquals(first.ticketId(), again.ticketId());
        assertEquals(1L, tickets.findByPurchase_Id(first.purchaseId()).stream().count());
    }

    private TicketType fixture(String label, Integer journeys) {
        return types.saveAndFlush(new TicketType("TKP10_SIM_" + label + "_"
                + UUID.randomUUID().toString().substring(0, 8),
                "TKP10 simulator test-only: " + label,
                new BigDecimal("2.50"), "EUR", journeys, "PER_JOURNEY", true));
    }
}
