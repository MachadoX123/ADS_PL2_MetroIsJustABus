package com.metroisjustabus.ticketing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.mock.mockito.MockBean;
import com.metroisjustabus.ticketing.security.CoreIdentityClient;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * TASK-TKP-01 / Scenario 1: test-first, API + REAL PostgreSQL assertions.
 *
 * Initially RED: purchase API, schema and payment adapter do not yet exist.
 * The test deliberately asserts the HTTP outcome BEFORE asserting persistence,
 * so it fails on the missing purchase endpoint rather than a missing SQL table.
 * It is NOT a substitute for a real Core login/revocation integration test.
 */
@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "jwt.secret=0123456789abcdef0123456789abcdef",
        // Proposed test-only control for TASK-TKP-08's in-process simulator.
        // The application adapter must implement/confirm this configuration.
        "ticketing.payment.simulator.default-outcome=APPROVED"
})
class TicketPurchaseAcceptanceTest {

    private static final String TEST_JWT_SECRET = "0123456789abcdef0123456789abcdef";
    private static final String PURCHASE_PATH = "/api/v1/ticketing/purchases";
    private static final String TICKETS_PATH = "/api/v1/ticketing/tickets";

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

    @MockBean
    private CoreIdentityClient coreIdentityClient;

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    @Autowired
    TicketPurchaseAcceptanceTest(MockMvc mockMvc, JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    @Test
    void purchase_AuthenticatedPassengerApprovedPayment_IssuesOnePersistedTicket() throws Exception {
        // REQ-TKP-02/03/04/09/11; Scenario 1. Values are fixtures, not official fares.
        UUID passengerId = UUID.randomUUID();
        UUID ticketTypeId = availableSingleJourneyFixtureIfSchemaExists();
        String idempotencyKey = "tkp-scenario1-" + UUID.randomUUID();
        String jwt = signedPassengerFixtureToken(passengerId);
        // Only the external Core auth lookup is stubbed; DB and future payment remain real.
        // Keeps the established RED baseline focused on the missing purchase endpoint.
        when(coreIdentityClient.validate(eq(jwt), isNull()))
                .thenReturn(new CoreIdentityClient.CoreUser(passengerId, "passenger"));

        // First RED stage: the Ticketing purchase endpoint is not implemented.
        // No service/repository/payment behavior is mocked here.
        MvcResult result = mockMvc.perform(post(PURCHASE_PATH)
                        .header("Authorization", "Bearer " + jwt)
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("ticketTypeId", ticketTypeId))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.purchaseStatus").value("COMPLETED"))
                .andExpect(jsonPath("$.ticketState").value("COMPRADO"))
                .andReturn();

        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        UUID purchaseId = UUID.fromString(response.path("purchaseId").asText());
        UUID ticketId = UUID.fromString(response.path("ticketId").asText());

        // These are real SQL queries against the Testcontainers PostgreSQL DB;
        // no mocks and no production tables are created by this test.
        assertEquals(1L, count("SELECT COUNT(*) FROM purchases WHERE passenger_id = ? AND idempotency_key = ?",
                passengerId, idempotencyKey));
        assertEquals(1L, count("SELECT COUNT(*) FROM tickets WHERE purchase_id = ?", purchaseId));
        assertEquals(1L, count("SELECT COUNT(*) FROM tickets WHERE id = ? AND passenger_id = ? AND ticket_type_id = ?",
                ticketId, passengerId, ticketTypeId));
        assertEquals(1L, count("SELECT COUNT(*) FROM purchases WHERE id = ? AND ticket_type_id = ? AND status = ?",
                purchaseId, ticketTypeId, "COMPLETED"));

        Map<String, Object> storedTicket = jdbc.queryForMap(
                "SELECT state, remaining_journeys, first_validated_at FROM tickets WHERE id = ?", ticketId);
        assertEquals("COMPRADO", storedTicket.get("state"));
        assertEquals(1, ((Number) storedTicket.get("remaining_journeys")).intValue());
        assertNull(storedTicket.get("first_validated_at"), "Issuance must not activate/validate the ticket");

        MvcResult listResult = mockMvc.perform(get(TICKETS_PATH)
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode myTickets = objectMapper.readTree(listResult.getResponse().getContentAsString());
        assertTrue(myTickets.isArray(), "Proposed GET /tickets contract is a JSON list");
        assertFalse(myTickets.isEmpty(), "Newly issued ticket must be discoverable by its owner");
        boolean found = false;
        for (JsonNode ticket : myTickets) {
            if (ticketId.toString().equals(ticket.path("ticketId").asText())) {
                assertEquals(ticketTypeId.toString(), ticket.path("ticketTypeId").asText());
                assertEquals("COMPRADO", ticket.path("state").asText());
                found = true;
            }
        }
        assertTrue(found, "Passenger's list must include the persisted ticket");
    }

    private long count(String sql, Object... args) {
        Long count = jdbc.queryForObject(sql, Long.class, args);
        assertNotNull(count);
        return count;
    }

    /**
     * The schema belongs to TASK-TKP-03, not TASK-TKP-01. Until the migration
     * exists there is no table to seed: the acceptance test can still run and
     * show its first behavioral failure (HTTP 404 rather than expected 201).
     * Once V1 is present, this inserts a deterministic *test-only* fare/type.
     */
    private UUID availableSingleJourneyFixtureIfSchemaExists() {
        String table = jdbc.queryForObject("SELECT to_regclass('public.ticket_types')::text", String.class);
        if (table == null) {
            return UUID.randomUUID();
        }
        List<UUID> existing = jdbc.query(
                "SELECT id FROM ticket_types WHERE code = ? AND is_available = TRUE LIMIT 1",
                (rs, row) -> rs.getObject("id", UUID.class), "SINGLE_JOURNEY");
        if (!existing.isEmpty()) {
            return existing.get(0);
        }
        UUID ticketTypeId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO ticket_types (id, code, name, price_amount, currency_code,
                                          journey_limit, validity_policy, is_available,
                                          created_at, updated_at)
                VALUES (?, 'SINGLE_JOURNEY', 'Single journey - acceptance fixture',
                        2.50, 'EUR', 1, 'PER_JOURNEY', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """, ticketTypeId);
        return ticketTypeId;
    }

    /**
     * JWT fixture with Core-compatible sub/role/ver/iat/exp, signed with a
     * 32-byte HMAC key (HS256). This does NOT prove Core's server-side token
     * version/revocation check; that remains a separate TASK-TKP-05 test.
     */
    private String signedPassengerFixtureToken(UUID passengerId) throws Exception {
        long now = Instant.now().getEpochSecond();
        String header = encodeBase64Url(objectMapper.writeValueAsBytes(
                Map.of("alg", "HS256", "typ", "JWT")));
        String payload = encodeBase64Url(objectMapper.writeValueAsBytes(Map.of(
                "sub", passengerId.toString(),
                "role", "passenger",
                "ver", 0,
                "iat", now,
                "exp", now + 3600)));
        String signedPart = header + "." + payload;
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(TEST_JWT_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String signature = encodeBase64Url(mac.doFinal(signedPart.getBytes(StandardCharsets.US_ASCII)));
        return signedPart + "." + signature;
    }

    private static String encodeBase64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
