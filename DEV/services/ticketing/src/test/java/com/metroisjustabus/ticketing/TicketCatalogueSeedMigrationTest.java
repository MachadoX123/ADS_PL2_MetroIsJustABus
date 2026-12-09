package com.metroisjustabus.ticketing;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** PR #9 review: verify runtime seed data independently of test-only fixtures. */
@Testcontainers
class TicketCatalogueSeedMigrationTest {

    private static final String CATALOGUE_VERSION = "3";

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("ticketing_db")
            .withUsername("mjb")
            .withPassword("mjb_test_password");

    private String schema;
    private JdbcTemplate jdbc;

    @BeforeEach
    void createIsolatedSchema() {
        schema = "seed_" + UUID.randomUUID().toString().replace("-", "");
        new JdbcTemplate(dataSource(POSTGRES.getJdbcUrl())).execute("CREATE SCHEMA " + schema);
        String separator = POSTGRES.getJdbcUrl().contains("?") ? "&" : "?";
        jdbc = new JdbcTemplate(dataSource(POSTGRES.getJdbcUrl() + separator + "currentSchema=" + schema));
    }

    @AfterEach
    void dropIsolatedSchema() {
        new JdbcTemplate(dataSource(POSTGRES.getJdbcUrl())).execute("DROP SCHEMA " + schema + " CASCADE");
    }

    @Test
    void migration_FreshDatabase_SeedsFourAvailableDemoTypesWithoutPurchases() {
        migrations("latest").migrate();

        assertEquals(List.of(
                Map.of("code", "DAILY_24H", "name", "Demo - Daily Pass (24h)",
                        "price", "3.00", "currency", "EUR", "journeys", "unlimited",
                        "policy", "FIRST_ACCEPTED_VALIDATION", "available", "true"),
                Map.of("code", "MONTHLY_PASS", "name", "Demo - Monthly Pass",
                        "price", "4.00", "currency", "EUR", "journeys", "unlimited",
                        "policy", "FIRST_ACCEPTED_VALIDATION", "available", "true"),
                Map.of("code", "SINGLE_JOURNEY", "name", "Demo - Single Journey",
                        "price", "1.00", "currency", "EUR", "journeys", "1",
                        "policy", "PER_JOURNEY", "available", "true"),
                Map.of("code", "TEN_JOURNEYS", "name", "Demo - 10 Journeys",
                        "price", "2.00", "currency", "EUR", "journeys", "10",
                        "policy", "PER_JOURNEY", "available", "true")),
                jdbc.query("""
                        SELECT code, name, price_amount, currency_code, journey_limit,
                               validity_policy, is_available FROM ticket_types ORDER BY code
                        """, (rs, row) -> Map.of(
                                "code", rs.getString("code"), "name", rs.getString("name"),
                                "price", rs.getBigDecimal("price_amount").toPlainString(),
                                "currency", rs.getString("currency_code"),
                                "journeys", rs.getObject("journey_limit") == null
                                        ? "unlimited" : rs.getString("journey_limit"),
                                "policy", rs.getString("validity_policy"),
                                "available", String.valueOf(rs.getBoolean("is_available")))));
        assertEquals(0L, count("purchases"));
        assertEquals(0L, count("tickets"));
        assertEquals(0L, count("validation_event_outbox"));
        assertEquals(1L, jdbc.queryForObject("""
                SELECT COUNT(*) FROM flyway_schema_history
                 WHERE version = '3' AND success = TRUE
                   AND script = 'V3__seed_ticket_catalogue.sql'
                """, Long.class));
    }

    @Test
    void migration_ExistingV2Catalogue_PreservesConfiguredTypeAndPurchase() {
        migrations("2").migrate();
        UUID typeId = UUID.randomUUID();
        UUID purchaseId = UUID.randomUUID();
        UUID passengerId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO ticket_types
                    (id, code, name, price_amount, currency_code, journey_limit,
                     validity_policy, is_available)
                VALUES (?, 'SINGLE_JOURNEY', 'Existing configured fare', 9.99,
                        'EUR', 1, 'PER_JOURNEY', FALSE)
                """, typeId);
        jdbc.update("""
                INSERT INTO ticket_types
                    (code, name, price_amount, currency_code, journey_limit, validity_policy)
                VALUES ('DEMO_SINGLE_1', 'Existing local demo', 2.50, 'EUR', 1, 'PER_JOURNEY')
                """);
        jdbc.update("""
                INSERT INTO purchases
                    (id, passenger_id, ticket_type_id, idempotency_key, request_fingerprint,
                     status, amount_snapshot, currency_snapshot, payment_operation_id)
                VALUES (?, ?, ?, 'seed-review', ?, 'COMPLETED', 9.99, 'EUR', ?)
                """, purchaseId, passengerId, typeId, "a".repeat(64), UUID.randomUUID());
        jdbc.update("""
                INSERT INTO tickets (purchase_id, ticket_type_id, passenger_id,
                                     state, remaining_journeys)
                VALUES (?, ?, ?, 'COMPRADO', 1)
                """, purchaseId, typeId, passengerId);
        List<Map<String, Object>> beforeTypes = jdbc.queryForList("SELECT * FROM ticket_types ORDER BY code");
        List<Map<String, Object>> beforePurchases = jdbc.queryForList("SELECT * FROM purchases");
        String coreTicketColumns = """
                SELECT id, purchase_id, ticket_type_id, passenger_id, state,
                       remaining_journeys, first_validated_at, expires_at, created_at, updated_at
                  FROM tickets
                """;
        List<Map<String, Object>> beforeTickets = jdbc.queryForList(coreTicketColumns);

        migrations("latest").migrate();

        assertEquals(beforeTypes, jdbc.queryForList("""
                SELECT * FROM ticket_types WHERE code IN ('SINGLE_JOURNEY', 'DEMO_SINGLE_1')
                 ORDER BY code
                """));
        assertEquals(beforePurchases, jdbc.queryForList("SELECT * FROM purchases"));
        assertEquals(beforeTickets, jdbc.queryForList(coreTicketColumns));
        assertEquals(0L, count("validation_event_outbox"));
        assertEquals(5L, count("ticket_types"));
        assertEquals(4L, jdbc.queryForObject(
                "SELECT COUNT(*) FROM ticket_types WHERE is_available = TRUE", Long.class));
    }

    @Test
    void migration_Rerun_DoesNotDuplicateTypesOrResetEditedPrice() {
        migrations("latest").migrate();
        jdbc.update("""
                UPDATE ticket_types SET price_amount = ?, is_available = FALSE
                 WHERE code = 'MONTHLY_PASS'
                """, new BigDecimal("12.34"));
        List<Map<String, Object>> before = jdbc.queryForList("SELECT * FROM ticket_types ORDER BY code");

        assertEquals(0, migrations("latest").migrate().migrationsExecuted);

        assertEquals(before, jdbc.queryForList("SELECT * FROM ticket_types ORDER BY code"));
        assertEquals(4L, count("ticket_types"));
    }

    @Test
    void migration_ExistingV3Database_AddsValidationHistoryWithoutChangingIssuedTickets() {
        migrations(CATALOGUE_VERSION).migrate();
        UUID passengerId = UUID.randomUUID();
        UUID purchaseId = jdbc.queryForObject("""
                INSERT INTO purchases (passenger_id, ticket_type_id, idempotency_key, request_fingerprint,
                                       status, amount_snapshot, currency_snapshot, payment_operation_id)
                SELECT ?, id, 'validation-upgrade', ?, 'COMPLETED', price_amount, currency_code, ?
                FROM ticket_types WHERE code = 'SINGLE_JOURNEY'
                RETURNING id
                """, UUID.class, passengerId, "a".repeat(64), UUID.randomUUID());
        jdbc.update("""
                INSERT INTO tickets (purchase_id, ticket_type_id, passenger_id, remaining_journeys)
                SELECT id, ticket_type_id, passenger_id, 1 FROM purchases WHERE id = ?
                """, purchaseId);

        List<Map<String, Object>> catalogueBefore = jdbc.queryForList("SELECT * FROM ticket_types ORDER BY code");
        List<Map<String, Object>> purchasesBefore = jdbc.queryForList("SELECT * FROM purchases");
        String coreTicketColumns = """
                SELECT id, purchase_id, ticket_type_id, passenger_id, state,
                       remaining_journeys, first_validated_at, expires_at, created_at, updated_at
                  FROM tickets
                """;
        List<Map<String, Object>> ticketsBefore = jdbc.queryForList(coreTicketColumns);

        migrations("latest").migrate();

        assertEquals(0L, count("validation_event_outbox"));
        assertEquals(0L, count("ticket_validations"));
        assertEquals(catalogueBefore, jdbc.queryForList("SELECT * FROM ticket_types ORDER BY code"));
        assertEquals(purchasesBefore, jdbc.queryForList("SELECT * FROM purchases"));
        assertEquals(ticketsBefore, jdbc.queryForList(coreTicketColumns));
    }

    private DriverManagerDataSource dataSource(String url) {
        return new DriverManagerDataSource(url, POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    private Flyway migrations(String target) {
        return Flyway.configure().dataSource(jdbc.getDataSource())
                .locations("classpath:db/migration").schemas(schema).defaultSchema(schema)
                .target(target).load();
    }

    private long count(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Long.class);
    }
}
