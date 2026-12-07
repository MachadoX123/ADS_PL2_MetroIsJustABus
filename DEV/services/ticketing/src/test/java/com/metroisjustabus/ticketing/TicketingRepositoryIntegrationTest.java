package com.metroisjustabus.ticketing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.metroisjustabus.ticketing.catalogue.TicketType;
import com.metroisjustabus.ticketing.catalogue.TicketTypeRepository;
import com.metroisjustabus.ticketing.purchase.Purchase;
import com.metroisjustabus.ticketing.purchase.PurchaseRepository;
import com.metroisjustabus.ticketing.ticket.Ticket;
import com.metroisjustabus.ticketing.ticket.TicketRepository;
import com.metroisjustabus.ticketing.ticket.TicketState;
import com.metroisjustabus.ticketing.validation.TicketValidation;
import com.metroisjustabus.ticketing.validation.TicketValidationRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.jdbc.Sql;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** TASK-TKP-04: repository mappings, SQL constraints and owner-scoped reads against PostgreSQL 16. */
@Testcontainers
@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class TicketingRepositoryIntegrationTest {

    private static final Instant VALIDATED_AT = Instant.parse("2026-11-28T15:00:00Z");
    private static final LocalDate SERVICE_DATE = LocalDate.of(2026, 11, 28);

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("ticketing_db")
            .withUsername("mjb")
            .withPassword("mjb_test_password");

    @DynamicPropertySource
    static void registerPostgresProperties(DynamicPropertyRegistry registry) {
        registry.add("DB_HOST", POSTGRES::getHost);
        registry.add("DB_PORT", () -> String.valueOf(POSTGRES.getMappedPort(5432)));
        registry.add("DB_NAME", POSTGRES::getDatabaseName);
        registry.add("DB_USER", POSTGRES::getUsername);
        registry.add("DB_PASSWORD", POSTGRES::getPassword);
    }

    private final TestEntityManager entityManager;
    private final TicketTypeRepository types;
    private final PurchaseRepository purchases;
    private final TicketRepository tickets;
    private final TicketValidationRepository validations;

    @Autowired
    TicketingRepositoryIntegrationTest(TestEntityManager entityManager, TicketTypeRepository types,
                                       PurchaseRepository purchases, TicketRepository tickets,
                                       TicketValidationRepository validations) {
        this.entityManager = entityManager;
        this.types = types;
        this.purchases = purchases;
        this.tickets = tickets;
        this.validations = validations;
    }

    @Test
    @Sql(statements = "TRUNCATE TABLE tickets, purchases, ticket_types CASCADE")
    void catalogue_AvailableType_FindsCodeAndPrice() {
        TicketType available = types.saveAndFlush(type("CATALOGUE_AVAILABLE", true));
        types.saveAndFlush(type("CATALOGUE_DISABLED", false));

        TicketType result = types.findByCodeAndAvailableTrue(available.getCode()).orElseThrow();
        assertEquals(available.getId(), result.getId());
        assertEquals(new BigDecimal("2.50"), result.getPriceAmount());
        assertEquals("EUR", result.getCurrencyCode());
        assertEquals(1, result.getJourneyLimit());
        assertEquals(List.of("CATALOGUE_AVAILABLE"),
                types.findByAvailableTrueOrderByCodeAsc().stream().map(TicketType::getCode).toList());
        assertTrue(types.findByCodeAndAvailableTrue("CATALOGUE_DISABLED").isEmpty());
        assertNotNull(result.getCreatedAt());
    }

    @Test
    void purchase_ValidOperation_FindsByPassengerAndIdempotencyKey() {
        TicketType ticketType = types.saveAndFlush(type("PURCHASE_LOOKUP", true));
        UUID passenger = UUID.randomUUID();
        Purchase saved = purchases.saveAndFlush(purchase(passenger, ticketType, "key-1", UUID.randomUUID()));

        entityManager.clear(); // Force a real PostgreSQL read instead of a managed-entity cache hit.
        Purchase found = purchases.findByPassengerIdAndIdempotencyKey(passenger, "key-1")
                .orElseThrow();
        assertEquals(saved.getId(), found.getId());
        assertEquals(ticketType.getId(), found.getTicketType().getId());
        assertEquals("PENDING_PAYMENT", found.getStatus());
        assertEquals(new BigDecimal("2.50"), found.getAmountSnapshot());
        assertNotNull(found.getCreatedAt());
        assertNotNull(found.getUpdatedAt());
        assertTrue(purchases.findByPassengerIdAndIdempotencyKey(UUID.randomUUID(), "key-1")
                .isEmpty());
    }

    @Test
    void purchase_SamePassengerAndKey_RejectsDuplicate() {
        TicketType ticketType = types.saveAndFlush(type("PURCHASE_UNIQUE", true));
        UUID passenger = UUID.randomUUID();
        purchases.saveAndFlush(purchase(passenger, ticketType, "duplicate", UUID.randomUUID()));

        // Test transaction is rolled back after the expected PostgreSQL constraint error.
        assertThrows(DataIntegrityViolationException.class,
                () -> purchases.saveAndFlush(purchase(passenger, ticketType, "duplicate", UUID.randomUUID())));
    }

    @Test
    void purchase_SamePaymentOperation_RejectsDuplicate() {
        TicketType ticketType = types.saveAndFlush(type("PAYMENT_UNIQUE", true));
        UUID operationId = UUID.randomUUID();
        purchases.saveAndFlush(purchase(UUID.randomUUID(), ticketType, "key-one", operationId));

        assertThrows(DataIntegrityViolationException.class,
                () -> purchases.saveAndFlush(purchase(UUID.randomUUID(), ticketType, "key-two", operationId)));
    }

    @Test
    void purchase_ExistingOperation_CanBeLockedForUpdate() {
        TicketType ticketType = types.saveAndFlush(type("PURCHASE_LOCK", true));
        Purchase saved = purchases.saveAndFlush(purchase(UUID.randomUUID(), ticketType,
                "lock-key", UUID.randomUUID()));

        // @DataJpaTest wraps the method in a transaction, as required by PESSIMISTIC_WRITE.
        assertEquals(saved.getId(), purchases.findByIdForUpdate(saved.getId()).orElseThrow().getId());
    }

    @Test
    void ticket_IssuedTicket_RetainsPurchaseTypeStateAndValidity() {
        TicketType ticketType = types.saveAndFlush(type("ISSUE_TICKET", true));
        UUID passenger = UUID.randomUUID();
        Purchase purchase = purchases.saveAndFlush(purchase(passenger, ticketType,
                "issued", UUID.randomUUID()));
        Ticket issued = tickets.saveAndFlush(new Ticket(purchase, ticketType, passenger, 1));

        entityManager.clear(); // Confirm the FK mappings survive a database round-trip.
        Ticket reloaded = tickets.findByPurchase_Id(purchase.getId()).orElseThrow();
        assertEquals(issued.getId(), reloaded.getId());
        assertEquals(purchase.getId(), reloaded.getPurchase().getId());
        assertEquals(ticketType.getId(), reloaded.getTicketType().getId());
        assertEquals(TicketState.COMPRADO, reloaded.getState());
        assertEquals(1, reloaded.getRemainingJourneys());
        assertNull(reloaded.getFirstValidatedAt());
        assertNull(reloaded.getExpiresAt());
        assertNotNull(reloaded.getCreatedAt());
    }

    @Test
    void ticket_OwnerScopedQuery_ExcludesOtherPassengerTickets() {
        TicketType ticketType = types.saveAndFlush(type("OWNER_SCOPE", true));
        UUID passengerA = UUID.randomUUID();
        UUID passengerB = UUID.randomUUID();
        Purchase purchaseA = purchases.saveAndFlush(purchase(passengerA, ticketType,
                "owner-a", UUID.randomUUID()));
        Purchase purchaseB = purchases.saveAndFlush(purchase(passengerB, ticketType,
                "owner-b", UUID.randomUUID()));
        Ticket ticketA = tickets.saveAndFlush(new Ticket(purchaseA, ticketType, passengerA, 1));
        Ticket ticketB = tickets.saveAndFlush(new Ticket(purchaseB, ticketType, passengerB, 1));

        List<Ticket> aTickets = tickets.findByPassengerIdOrderByCreatedAtDesc(passengerA);
        assertEquals(1, aTickets.size());
        assertEquals(ticketA.getId(), aTickets.get(0).getId());
        assertTrue(tickets.findByIdAndPassengerId(ticketB.getId(), passengerA).isEmpty());
        assertTrue(purchases.findByIdAndPassengerId(purchaseB.getId(), passengerA).isEmpty());
        assertFalse(tickets.findByIdAndPassengerId(ticketA.getId(), passengerA).isEmpty());
        assertEquals(1, tickets.findByPassengerIdOrderByCreatedAtDesc(passengerB).size());
    }

    @Test
    void ticket_DuplicatePurchaseIssue_RejectsSecondTicket() {
        TicketType ticketType = types.saveAndFlush(type("TICKET_UNIQUE", true));
        UUID passenger = UUID.randomUUID();
        Purchase purchase = purchases.saveAndFlush(purchase(passenger, ticketType,
                "issue-once", UUID.randomUUID()));
        tickets.saveAndFlush(new Ticket(purchase, ticketType, passenger, 1));

        // Provisional DEC-TKP-01 is enforced by V1's UNIQUE(purchase_id).
        assertThrows(DataIntegrityViolationException.class,
                () -> tickets.saveAndFlush(new Ticket(purchase, ticketType, passenger, 1)));
    }

    @Test
    void validation_AcceptedHistory_RetainsIdentityAndReplayFields() {
        UUID ticketId = issuedTicketId();
        UUID occurrenceId = UUID.randomUUID();
        UUID plannedTripId = UUID.randomUUID();
        UUID operatorId = UUID.randomUUID();
        TicketValidation saved = validations.saveAndFlush(new TicketValidation(
                ticketId, occurrenceId, plannedTripId, SERVICE_DATE, operatorId, "accepted", VALIDATED_AT));

        entityManager.clear();
        TicketValidation reloaded = validations.findByOperatorIdAndIdempotencyKey(operatorId, "accepted")
                .orElseThrow();

        assertEquals(saved.getId(), reloaded.getId());
        assertEquals(ticketId, reloaded.getTicketId());
        assertEquals(occurrenceId, reloaded.getOccurrenceId());
        assertEquals(plannedTripId, reloaded.getPlannedTripId());
        assertEquals(SERVICE_DATE, reloaded.getServiceDate());
        assertEquals(VALIDATED_AT, reloaded.getValidatedAt());
        assertEquals("ACCEPTED", reloaded.getOutcome());
        assertTrue(validations.existsByTicketIdAndOccurrenceId(ticketId, occurrenceId));
        assertFalse(validations.existsByTicketIdAndOccurrenceId(ticketId, UUID.randomUUID()));
        assertTrue(validations.findByOperatorIdAndIdempotencyKey(UUID.randomUUID(), "accepted").isEmpty());
    }

    @Test
    void validation_SameTicketAndOccurrence_RejectsSecondHistoryEntry() {
        UUID ticketId = issuedTicketId();
        UUID occurrenceId = UUID.randomUUID();
        UUID plannedTripId = UUID.randomUUID();
        validations.saveAndFlush(new TicketValidation(
                ticketId, occurrenceId, plannedTripId, SERVICE_DATE, UUID.randomUUID(), "first", VALIDATED_AT));

        assertThrows(DataIntegrityViolationException.class,
                () -> validations.saveAndFlush(new TicketValidation(ticketId, occurrenceId, plannedTripId,
                        SERVICE_DATE, UUID.randomUUID(), "second", VALIDATED_AT)));
    }

    @Test
    void validation_SameOperatorAndKey_RejectsHistoryForDifferentOccurrence() {
        UUID ticketId = issuedTicketId();
        UUID plannedTripId = UUID.randomUUID();
        UUID operatorId = UUID.randomUUID();
        validations.saveAndFlush(new TicketValidation(ticketId, UUID.randomUUID(), plannedTripId,
                SERVICE_DATE, operatorId, "reused-key", VALIDATED_AT));

        assertThrows(DataIntegrityViolationException.class,
                () -> validations.saveAndFlush(new TicketValidation(ticketId, UUID.randomUUID(), plannedTripId,
                        SERVICE_DATE.plusDays(1), operatorId, "reused-key", VALIDATED_AT)));
    }

    private UUID issuedTicketId() {
        TicketType ticketType = types.findByCodeAndAvailableTrue("SINGLE_JOURNEY").orElseThrow();
        UUID passengerId = UUID.randomUUID();
        Purchase issuedPurchase = purchases.saveAndFlush(
                purchase(passengerId, ticketType, "validation-fixture", UUID.randomUUID()));
        return tickets.saveAndFlush(new Ticket(issuedPurchase, ticketType, passengerId, 1)).getId();
    }

    private TicketType type(String code, boolean available) {
        return new TicketType(code, "Test ticket " + code, new BigDecimal("2.50"),
                "EUR", 1, "PER_JOURNEY", available);
    }

    private Purchase purchase(UUID passenger, TicketType ticketType, String key, UUID paymentOperationId) {
        return new Purchase(passenger, ticketType, key, "a".repeat(64),
                "PENDING_PAYMENT", new BigDecimal("2.50"), "EUR", paymentOperationId);
    }
}
