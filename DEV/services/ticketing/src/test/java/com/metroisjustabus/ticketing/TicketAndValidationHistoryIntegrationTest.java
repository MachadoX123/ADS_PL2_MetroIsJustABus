package com.metroisjustabus.ticketing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.metroisjustabus.ticketing.catalogue.TicketType;
import com.metroisjustabus.ticketing.catalogue.TicketTypeRepository;
import com.metroisjustabus.ticketing.purchase.Purchase;
import com.metroisjustabus.ticketing.purchase.PurchaseRepository;
import com.metroisjustabus.ticketing.ticket.PassengerTicketQueryService;
import com.metroisjustabus.ticketing.ticket.Ticket;
import com.metroisjustabus.ticketing.ticket.TicketRepository;
import com.metroisjustabus.ticketing.ticket.api.dto.TicketSummaryResponse;
import com.metroisjustabus.ticketing.validation.TicketValidation;
import com.metroisjustabus.ticketing.validation.TicketValidationRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Integration tests verifying RF-055 history preservation for tickets, purchases, and validations
 * on PostgreSQL 16 + Flyway V6.
 */
@Testcontainers
@SpringBootTest
@ActiveProfiles("test")
class TicketAndValidationHistoryIntegrationTest {

    private static final String UPGRADE_SCHEMA = "rf055_ticketing_upgrade";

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

    @Autowired
    private TicketTypeRepository ticketTypes;

    @Autowired
    private PurchaseRepository purchases;

    @Autowired
    private TicketRepository tickets;

    @Autowired
    private TicketValidationRepository validations;

    @Autowired
    private PassengerTicketQueryService passengerTicketQueryService;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void catalogueUpdate_afterTicketIssuance_preservesTicketAndPurchaseSnapshots() {
        TicketType originalType = ticketTypes.saveAndFlush(new TicketType(
                "HIST_SINGLE_" + UUID.randomUUID().toString().substring(0, 6),
                "Original Single Journey",
                new BigDecimal("1.50"),
                "EUR",
                1,
                "PER_JOURNEY",
                true));
        UUID passengerId = UUID.randomUUID();

        Purchase purchase = purchases.saveAndFlush(new Purchase(
                passengerId,
                originalType,
                "idemp-" + UUID.randomUUID(),
                "a".repeat(64),
                "COMPLETED",
                originalType.getPriceAmount(),
                originalType.getCurrencyCode(),
                UUID.randomUUID()));
        Ticket issued = tickets.saveAndFlush(new Ticket(purchase, originalType, passengerId, 1));

        // Simulate later staff catalogue edits: rename, reprice, and deactivate ticket type.
        jdbc.update("""
                UPDATE ticket_types
                   SET name = 'Renamed Fare 2027',
                       price_amount = 3.25,
                       is_available = FALSE
                 WHERE id = ?
                """, originalType.getId());

        List<TicketSummaryResponse> summaries = passengerTicketQueryService.listForPassenger(passengerId);
        assertThat(summaries).hasSize(1);
        assertThat(summaries.get(0).ticketId()).isEqualTo(issued.getId());
        assertThat(summaries.get(0).ticketTypeName()).isEqualTo("Original Single Journey");

        BigDecimal savedAmount = jdbc.queryForObject(
                "SELECT amount_snapshot FROM purchases WHERE id = ?", BigDecimal.class, purchase.getId());
        assertThat(savedAmount).isEqualByComparingTo("1.50");
    }

    @Test
    void deleteOrMutateHistory_ticketsPurchasesAndValidations_rejectsWithDataIntegrityViolation() {
        TicketType type = ticketTypes.saveAndFlush(new TicketType(
                "HIST_DEL_" + UUID.randomUUID().toString().substring(0, 6),
                "Protected Ticket Type",
                new BigDecimal("2.00"),
                "EUR",
                10,
                "PER_JOURNEY",
                true));
        UUID passengerId = UUID.randomUUID();
        Purchase purchase = purchases.saveAndFlush(new Purchase(
                passengerId,
                type,
                "idemp-" + UUID.randomUUID(),
                "b".repeat(64),
                "COMPLETED",
                type.getPriceAmount(),
                type.getCurrencyCode(),
                UUID.randomUUID()));
        Ticket ticket = tickets.saveAndFlush(new Ticket(purchase, type, passengerId, 10));
        TicketValidation validation = validations.saveAndFlush(new TicketValidation(
                ticket.getId(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                LocalDate.of(2026, 12, 7),
                UUID.randomUUID(),
                "val-" + UUID.randomUUID(),
                Instant.now()));

        assertThatThrownBy(() -> jdbc.update("DELETE FROM ticket_types WHERE id = ?", type.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("DELETE FROM purchases WHERE id = ?", purchase.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("DELETE FROM tickets WHERE id = ?", ticket.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("DELETE FROM ticket_validations WHERE id = ?", validation.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "UPDATE ticket_validations SET service_date = DATE '2025-01-01' WHERE id = ?",
                validation.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Immutable ticket identity and snapshot columns cannot be mutated via UPDATE (B3).
        assertThatThrownBy(() -> jdbc.update(
                "UPDATE tickets SET ticket_type_name_snapshot = 'Tampered' WHERE id = ?", ticket.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "UPDATE tickets SET ticket_type_code_snapshot = 'TAMPERED' WHERE id = ?", ticket.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "UPDATE tickets SET validity_policy_snapshot = 'TAMPERED' WHERE id = ?", ticket.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "UPDATE tickets SET passenger_id = ? WHERE id = ?", UUID.randomUUID(), ticket.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "UPDATE tickets SET purchase_id = ? WHERE id = ?", UUID.randomUUID(), ticket.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "UPDATE tickets SET ticket_type_id = ? WHERE id = ?", UUID.randomUUID(), ticket.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Legitimate ticket lifecycle transitions remain allowed.
        jdbc.update("UPDATE tickets SET state = 'ATIVO', remaining_journeys = 9 WHERE id = ?", ticket.getId());
        assertThat(jdbc.queryForObject("SELECT state FROM tickets WHERE id = ?", String.class, ticket.getId()))
                .isEqualTo("ATIVO");

        assertThat(tickets.findById(ticket.getId())).isPresent();
        assertThat(validations.findById(validation.getId())).isPresent();
    }

    @Test
    void migration_upgradeFromV5_backfillsTicketTypeSnapshots() {
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .defaultSchema(UPGRADE_SCHEMA)
                .target("5")
                .load()
                .migrate();

        String url = POSTGRES.getJdbcUrl();
        JdbcTemplate legacy = new JdbcTemplate(new DriverManagerDataSource(
                url + (url.contains("?") ? "&" : "?") + "currentSchema=" + UPGRADE_SCHEMA,
                POSTGRES.getUsername(), POSTGRES.getPassword()));

        UUID typeId = UUID.randomUUID();
        UUID purchaseId = UUID.randomUUID();
        UUID ticketId = UUID.randomUUID();
        UUID passengerId = UUID.randomUUID();
        legacy.update("""
                INSERT INTO ticket_types (id, code, name, price_amount, currency_code, journey_limit, validity_policy)
                VALUES (?, 'LEGACY_PASS', 'Legacy Daily Pass', 6.00, 'EUR', NULL, 'FIRST_ACCEPTED_VALIDATION')
                """, typeId);
        legacy.update("""
                INSERT INTO purchases (id, passenger_id, ticket_type_id, idempotency_key,
                                       request_fingerprint, status, amount_snapshot,
                                       currency_snapshot, payment_operation_id)
                VALUES (?, ?, ?, 'legacy-key', ?, 'COMPLETED', 6.00, 'EUR', ?)
                """, purchaseId, passengerId, typeId, "c".repeat(64), UUID.randomUUID());
        legacy.update("""
                INSERT INTO tickets (id, purchase_id, ticket_type_id, passenger_id, state)
                VALUES (?, ?, ?, ?, 'COMPRADO')
                """, ticketId, purchaseId, typeId, passengerId);

        Flyway upgraded = Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .defaultSchema(UPGRADE_SCHEMA)
                .target("6")
                .load();
        assertThat(upgraded.migrate().migrationsExecuted).isEqualTo(1);
        assertThat(upgraded.info().current().getVersion().getVersion()).isEqualTo("6");

        String snapshotName = legacy.queryForObject(
                "SELECT ticket_type_name_snapshot FROM tickets WHERE id = ?", String.class, ticketId);
        String snapshotPolicy = legacy.queryForObject(
                "SELECT validity_policy_snapshot FROM tickets WHERE id = ?", String.class, ticketId);
        assertThat(snapshotName).isEqualTo("Legacy Daily Pass");
        assertThat(snapshotPolicy).isEqualTo("FIRST_ACCEPTED_VALIDATION");
    }
}
