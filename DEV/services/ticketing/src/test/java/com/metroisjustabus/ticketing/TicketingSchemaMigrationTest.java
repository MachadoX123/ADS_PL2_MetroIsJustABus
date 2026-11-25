package com.metroisjustabus.ticketing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.jdbc.Sql;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** TASK-TKP-03: validate V1 on an actual disposable PostgreSQL 16 database. */
@Testcontainers
@SpringBootTest
@ActiveProfiles("test")
class TicketingSchemaMigrationTest {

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

    private final JdbcTemplate jdbc;
    private final Flyway flyway;

    @Autowired
    TicketingSchemaMigrationTest(JdbcTemplate jdbc, Flyway flyway) {
        this.jdbc = jdbc;
        this.flyway = flyway;
    }

    @Test
    void migration_FreshPostgres_CreatesThreeTablesAndRecordsV1() {
        for (String name : new String[] {"ticket_types", "purchases", "tickets"}) {
            String table = jdbc.queryForObject(
                    "SELECT to_regclass('public.' || ?)::text", String.class, name);
            assertNotNull(table, "Flyway must create " + name);
        }
        Long applied = jdbc.queryForObject("""
                SELECT COUNT(*) FROM flyway_schema_history
                 WHERE version = '1' AND success = TRUE
                   AND script = 'V1__create_ticketing_purchase_tables.sql'
                """, Long.class);
        assertEquals(1L, applied);
    }

    @Test
    void migration_Rerun_DoesNotApplyV1Twice() {
        assertEquals(0, flyway.migrate().migrationsExecuted);
        Long applied = jdbc.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '1' AND success = TRUE",
                Long.class);
        assertEquals(1L, applied);
    }

    @Test
    void migration_RecoveryV2_AddsDurableAttemptAndLeaseColumns() {
        Long applied = jdbc.queryForObject("""
                SELECT COUNT(*) FROM flyway_schema_history
                 WHERE version = '2' AND success = TRUE
                   AND script = 'V2__add_purchase_recovery_tracking.sql'
                """, Long.class);
        assertEquals(1L, applied);
        Long columns = jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.columns
                 WHERE table_schema='public' AND table_name='purchases'
                   AND column_name IN ('recovery_attempts', 'recovery_lease_token', 'recovery_lease_until')
                """, Long.class);
        assertEquals(3L, columns);
    }

    @Test
    @Sql(scripts = "/db/fixtures/ticket_types.sql")
    void catalogue_TestFixtures_SupportFourTicketTypesWithoutProductionFares() {
        // The four test-only codes/prices are loaded from src/test/resources.

        Long fourTypes = jdbc.queryForObject("""
                SELECT COUNT(*) FROM ticket_types
                 WHERE code IN ('SINGLE_JOURNEY','TEN_JOURNEYS','DAILY_24H','MONTHLY_PASS')
                """, Long.class);
        assertEquals(4L, fourTypes);
        Long timePasses = jdbc.queryForObject("""
                SELECT COUNT(*) FROM ticket_types
                 WHERE code IN ('DAILY_24H','MONTHLY_PASS') AND journey_limit IS NULL
                """, Long.class);
        assertEquals(2L, timePasses);
    }

    @Test
    void catalogue_InvalidPriceOrDuplicateCode_RejectsWrite() {
        String code = "TEST_TYPE_" + UUID.randomUUID().toString().substring(0, 8);
        insertType(code, 1);
        assertThrows(DataIntegrityViolationException.class, () -> insertType(code, 1));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update("""
                INSERT INTO ticket_types
                    (id, code, name, price_amount, currency_code, journey_limit, validity_policy)
                VALUES (?, ?, 'Invalid price', -0.01, 'EUR', 1, 'PER_JOURNEY')
                """, UUID.randomUUID(), "NEGATIVE_" + UUID.randomUUID().toString().substring(0, 8)));
    }

    @Test
    void purchases_SamePassengerAndIdempotencyKey_RejectsDuplicate() {
        UUID typeId = insertType("TEST_IDEMP_" + UUID.randomUUID().toString().substring(0, 8), 1);
        UUID passengerId = UUID.randomUUID();
        String key = "purchase-" + UUID.randomUUID();
        insertPurchase(passengerId, typeId, key);

        assertThrows(DataIntegrityViolationException.class,
                () -> insertPurchase(passengerId, typeId, key));
        // The uniqueness scope belongs to the passenger, not all passengers.
        insertPurchase(UUID.randomUUID(), typeId, key);
        Long matching = jdbc.queryForObject(
                "SELECT COUNT(*) FROM purchases WHERE idempotency_key = ?", Long.class, key);
        assertEquals(2L, matching);
    }

    @Test
    void purchases_DuplicatePaymentOperationOrUnknownType_RejectsWrite() {
        UUID typeId = insertType("TEST_PAYMENT_" + UUID.randomUUID().toString().substring(0, 8), 1);
        UUID operationId = UUID.randomUUID();
        insertPurchase(UUID.randomUUID(), typeId, "key-" + UUID.randomUUID(), operationId);
        assertThrows(DataIntegrityViolationException.class,
                () -> insertPurchase(UUID.randomUUID(), typeId,
                        "key-" + UUID.randomUUID(), operationId));
        assertThrows(DataIntegrityViolationException.class,
                () -> insertPurchase(UUID.randomUUID(), UUID.randomUUID(),
                        "key-" + UUID.randomUUID()));
    }

    @Test
    void tickets_DuplicateIssueInvalidStateOrUnknownPurchase_RejectsWrite() {
        UUID typeId = insertType("TEST_TICKET_" + UUID.randomUUID().toString().substring(0, 8), 1);
        UUID passengerId = UUID.randomUUID();
        UUID purchaseId = insertPurchase(passengerId, typeId, "key-" + UUID.randomUUID());
        insertTicket(purchaseId, typeId, passengerId, "COMPRADO", 1);

        assertThrows(DataIntegrityViolationException.class,
                () -> insertTicket(purchaseId, typeId, passengerId, "COMPRADO", 1));
        assertThrows(DataIntegrityViolationException.class,
                () -> insertTicket(UUID.randomUUID(), typeId, passengerId, "COMPRADO", 1));

        UUID secondPurchase = insertPurchase(passengerId, typeId, "key-" + UUID.randomUUID());
        assertThrows(DataIntegrityViolationException.class,
                () -> insertTicket(secondPurchase, typeId, passengerId, "INVALID", 1));
        assertThrows(DataIntegrityViolationException.class,
                () -> insertTicket(secondPurchase, typeId, passengerId, "COMPRADO", -1));
        assertEquals(1L, jdbc.queryForObject(
                "SELECT COUNT(*) FROM tickets WHERE purchase_id = ?", Long.class, purchaseId));
    }

    private UUID insertType(String code, Integer journeys) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO ticket_types
                    (id, code, name, price_amount, currency_code, journey_limit, validity_policy)
                VALUES (?, ?, ?, ?, 'EUR', ?, ?)
                """, id, code, "Test type " + code, new BigDecimal("2.50"), journeys,
                journeys == null ? "FIRST_ACCEPTED_VALIDATION" : "PER_JOURNEY");
        return id;
    }

    private UUID insertPurchase(UUID passengerId, UUID typeId, String key) {
        return insertPurchase(passengerId, typeId, key, UUID.randomUUID());
    }

    private UUID insertPurchase(UUID passengerId, UUID typeId, String key,
                                UUID paymentOperationId) {
        UUID purchaseId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO purchases (id, passenger_id, ticket_type_id, idempotency_key,
                                       request_fingerprint, status, amount_snapshot,
                                       currency_snapshot, payment_operation_id)
                VALUES (?, ?, ?, ?, ?, 'PENDING_PAYMENT', ?, 'EUR', ?)
                """, purchaseId, passengerId, typeId, key, "a".repeat(64),
                new BigDecimal("2.50"), paymentOperationId);
        return purchaseId;
    }

    private void insertTicket(UUID purchaseId, UUID typeId, UUID passengerId,
                              String state, Integer journeys) {
        jdbc.update("""
                INSERT INTO tickets (id, purchase_id, ticket_type_id, passenger_id,
                                     state, remaining_journeys)
                VALUES (?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), purchaseId, typeId, passengerId, state, journeys);
    }
}
