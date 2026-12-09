package com.metroisjustabus.ticketing;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Date;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * PostgreSQL Testcontainers integration tests for RF-056 staff validation history query.
 */
@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "jwt.secret=" + TicketValidationHistoryQueryIntegrationTest.TEST_JWT_SECRET)
class TicketValidationHistoryQueryIntegrationTest {

    static final String TEST_JWT_SECRET = "0123456789abcdef0123456789abcdef";

    private static final String VALIDATIONS = "/api/v1/ticketing/validations";
    private static final UUID OPERATOR_ID = UUID.randomUUID();
    private static final UUID PASSENGER_ID = UUID.randomUUID();
    private static final String PASSENGER_TOKEN = fixtureToken(PASSENGER_ID, "passenger");

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("ticketing_db")
            .withUsername("mjb")
            .withPassword("mjb_test_password");

    private static HttpServer core;

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;

    @Autowired
    TicketValidationHistoryQueryIntegrationTest(MockMvc mockMvc, JdbcTemplate jdbc) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
    }

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("DB_HOST", POSTGRES::getHost);
        registry.add("DB_PORT", () -> POSTGRES.getMappedPort(5432));
        registry.add("DB_NAME", POSTGRES::getDatabaseName);
        registry.add("DB_USER", POSTGRES::getUsername);
        registry.add("DB_PASSWORD", POSTGRES::getPassword);
        core = startCoreFixture();
        registry.add("CORE_BASE_URL", () -> "http://127.0.0.1:" + core.getAddress().getPort());
    }

    @AfterAll
    static void stopCoreFixture() {
        if (core != null) {
            core.stop(0);
        }
    }

    @Test
    void listHistory_unauthenticated_returnsUnauthorized401() throws Exception {
        mockMvc.perform(get(VALIDATIONS))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }

    @Test
    void listHistory_passengerToken_returnsForbidden403() throws Exception {
        mockMvc.perform(get(VALIDATIONS)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + PASSENGER_TOKEN))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    @Test
    void listHistory_staffToken_returnsOrderedValidationsWithPreservedSnapshotsAndFilters() throws Exception {
        UUID firstTicketId = insertIssuedTicket("SINGLE_JOURNEY");
        UUID secondTicketId = insertIssuedTicket("MONTHLY_PASS");
        UUID tripA = UUID.randomUUID();
        UUID tripB = UUID.randomUUID();
        LocalDate dayA = LocalDate.of(2026, 12, 7);
        LocalDate dayB = LocalDate.of(2026, 12, 8);
        Instant t1 = Instant.parse("2026-12-07T08:30:00Z");
        Instant t2 = Instant.parse("2026-12-08T09:15:00Z");

        UUID firstValidationId = insertValidation(firstTicketId, UUID.randomUUID(), tripA, dayA, t1);
        UUID secondValidationId = insertValidation(secondTicketId, UUID.randomUUID(), tripB, dayB, t2);

        String originalSingleJourneyName = jdbc.queryForObject(
                "SELECT name FROM ticket_types WHERE code = 'SINGLE_JOURNEY'", String.class);
        assertNotNull(originalSingleJourneyName);

        // Mutate catalogue display name after issuance; RF-055/RF-056 must return preserved snapshot
        jdbc.update("UPDATE ticket_types SET name = 'Renamed Single Ticket' WHERE code = 'SINGLE_JOURNEY'");
        try {
            String staffToken = fixtureToken(OPERATOR_ID, "staff");

            // Filter by ticketId verifies preserved snapshot name and full metadata
            mockMvc.perform(get(VALIDATIONS)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                            .param("ticketId", firstTicketId.toString()))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Cache-Control", containsString("no-store")))
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].validationId").value(firstValidationId.toString()))
                    .andExpect(jsonPath("$[0].ticketId").value(firstTicketId.toString()))
                    .andExpect(jsonPath("$[0].ticketTypeCode").value("SINGLE_JOURNEY"))
                    .andExpect(jsonPath("$[0].ticketTypeName").value(originalSingleJourneyName))
                    .andExpect(jsonPath("$[0].plannedTripId").value(tripA.toString()))
                    .andExpect(jsonPath("$[0].serviceDate").value(dayA.toString()))
                    .andExpect(jsonPath("$[0].operatorId").value(OPERATOR_ID.toString()))
                    .andExpect(jsonPath("$[0].outcome").value("ACCEPTED"));

            // Filter by serviceDate and plannedTripId returns only the second validation
            mockMvc.perform(get(VALIDATIONS)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                            .param("plannedTripId", tripB.toString())
                            .param("serviceDate", dayB.toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].validationId").value(secondValidationId.toString()))
                    .andExpect(jsonPath("$[0].ticketTypeCode").value("MONTHLY_PASS"));

            // Filter by time window returns both ordered newest first, and limit=1 returns only the newest
            mockMvc.perform(get(VALIDATIONS)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                            .param("from", t1.toString())
                            .param("to", t2.toString())
                            .param("limit", "1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].validationId").value(secondValidationId.toString()));
        } finally {
            jdbc.update("UPDATE ticket_types SET name = ? WHERE code = 'SINGLE_JOURNEY'", originalSingleJourneyName);
        }
    }

    @Test
    void listHistory_invalidParameters_returnsBadRequest400() throws Exception {
        String staffToken = fixtureToken(OPERATOR_ID, "staff");

        mockMvc.perform(get(VALIDATIONS)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .param("limit", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        mockMvc.perform(get(VALIDATIONS)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .param("limit", "201"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        mockMvc.perform(get(VALIDATIONS)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .param("from", "2026-12-08T12:00:00Z")
                        .param("to", "2026-12-08T11:00:00Z"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        mockMvc.perform(get(VALIDATIONS)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .param("serviceDate", "2026-02-30"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        mockMvc.perform(get(VALIDATIONS)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                        .param("ticketId", "not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void migrationV7_applied_createsHistoryQueryIndexesOnTicketValidations() {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM pg_indexes
                 WHERE tablename = 'ticket_validations'
                   AND indexname IN (
                       'idx_ticket_validations_validated_at_id_desc',
                       'idx_ticket_validations_service_date_validated_at_desc',
                       'idx_ticket_validations_planned_trip_validated_at_desc'
                   )
                """, Integer.class);
        assertEquals(3, count);
    }

    private UUID insertIssuedTicket(String typeCode) {
        UUID passengerId = UUID.randomUUID();
        UUID purchaseId = jdbc.queryForObject("""
                INSERT INTO purchases (passenger_id, ticket_type_id, idempotency_key, request_fingerprint,
                                       status, amount_snapshot, currency_snapshot, payment_operation_id)
                SELECT ?, id, ?, ?, 'COMPLETED', price_amount, currency_code, ?
                FROM ticket_types WHERE code = ?
                RETURNING id
                """, UUID.class, passengerId, UUID.randomUUID().toString(), "0".repeat(64),
                UUID.randomUUID(), typeCode);
        UUID ticketId = jdbc.queryForObject("""
                INSERT INTO tickets (purchase_id, ticket_type_id, passenger_id, state, remaining_journeys)
                SELECT p.id, p.ticket_type_id, p.passenger_id, 'COMPRADO', tt.journey_limit
                FROM purchases p JOIN ticket_types tt ON tt.id = p.ticket_type_id WHERE p.id = ?
                RETURNING id
                """, UUID.class, purchaseId);
        assertNotNull(ticketId);
        return ticketId;
    }

    private UUID insertValidation(UUID ticketId, UUID occurrenceId, UUID plannedTripId,
                                  LocalDate serviceDate, Instant validatedAt) {
        UUID id = jdbc.queryForObject("""
                INSERT INTO ticket_validations (ticket_id, occurrence_id, planned_trip_id, service_date,
                                                operator_id, idempotency_key, validated_at, outcome)
                VALUES (?, ?, ?, ?, ?, ?, ?, 'ACCEPTED')
                RETURNING id
                """, UUID.class, ticketId, occurrenceId, plannedTripId, serviceDate,
                OPERATOR_ID, UUID.randomUUID().toString(), Timestamp.from(validatedAt));
        assertNotNull(id);
        return id;
    }

    private static String fixtureToken(UUID userId, String role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(userId.toString())
                .claim("role", role)
                .claim("ver", 0)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(300)))
                .signWith(Keys.hmacShaKeyFor(TEST_JWT_SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }

    private static HttpServer startCoreFixture() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/api/v1/auth/me", exchange -> {
                boolean passenger = ("Bearer " + PASSENGER_TOKEN)
                        .equals(exchange.getRequestHeaders().getFirst(HttpHeaders.AUTHORIZATION));
                respondJson(exchange, """
                        {"id":"%s","role":"%s"}
                        """.formatted(passenger ? PASSENGER_ID : OPERATOR_ID, passenger ? "passenger" : "staff"));
            });
            server.start();
            return server;
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static void respondJson(HttpExchange exchange, String json) throws IOException {
        try {
            byte[] response = json.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE);
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
        } finally {
            exchange.close();
        }
    }
}
