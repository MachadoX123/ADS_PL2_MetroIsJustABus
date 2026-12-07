package com.metroisjustabus.ticketing;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.metroisjustabus.ticketing.security.CoreIdentityClient;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpHeaders;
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

/** TASK-TKP-13: real MockMvc/security + real PostgreSQL owned-ticket listing. */
@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "jwt.secret=0123456789abcdef0123456789abcdef")
class PassengerTicketsIntegrationTest {

    private static final String SECRET = "0123456789abcdef0123456789abcdef";
    private static final String PATH = "/api/v1/ticketing/tickets";
    private static final Instant NOW = Instant.parse("2026-11-28T15:00:00Z");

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

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper mapper;
    @MockBean CoreIdentityClient core;
    @MockBean(name = "ticketValidationClock") Clock clock;

    @BeforeEach
    void setClock() {
        when(clock.instant()).thenReturn(NOW);
    }

    @Test
    void noTickets_ReturnsEmptyArrayAndNoStore() throws Exception {
        UUID passenger = UUID.randomUUID();
        MvcResult response = mvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, bearer(passenger)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(content().json("[]"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Cache-Control", "no-store"))
                .andReturn();
        assertEquals(0, json(response).size());
    }

    @Test
    void twoPassengers_EachSeesOnlyOwnedTickets() throws Exception {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID a1 = fixture(a, "SINGLE_JOURNEY", 1, "COMPRADO", null, null, Instant.now().minusSeconds(300));
        UUID a2 = fixture(a, "TEN_JOURNEYS", 10, "COMPRADO", null, null, Instant.now().minusSeconds(100));
        UUID b1 = fixture(b, "DAILY_24H", null, "COMPRADO", null, null, Instant.now());

        JsonNode ownedA = json(mvc.perform(get(PATH).header("Authorization", bearer(a)))
                .andExpect(status().isOk()).andReturn());
        JsonNode ownedB = json(mvc.perform(get(PATH).header("Authorization", bearer(b)))
                .andExpect(status().isOk()).andReturn());
        assertEquals(2, ownedA.size());
        assertTrue(hasTicket(ownedA, a1));
        assertTrue(hasTicket(ownedA, a2));
        assertFalse(hasTicket(ownedA, b1));
        assertEquals(1, ownedB.size());
        assertTrue(hasTicket(ownedB, b1));
    }

    @Test
    void spoofedPassengerQueryAndHeader_CannotChangeRepositoryOwner() throws Exception {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID owned = fixture(a, "SINGLE_JOURNEY", 1, "COMPRADO", null, null, Instant.now());
        UUID forbidden = fixture(b, "TEN_JOURNEYS", 10, "COMPRADO", null, null, Instant.now());
        JsonNode result = json(mvc.perform(get(PATH)
                        .param("passengerId", b.toString())
                        .param("userId", b.toString())
                        .header("X-Passenger-Id", b.toString())
                        .header("Authorization", bearer(a)))
                .andExpect(status().isOk()).andReturn());
        assertEquals(1, result.size());
        assertTrue(hasTicket(result, owned));
        assertFalse(hasTicket(result, forbidden));
    }

    @Test
    void purchasedSingleJourney_ContainsTypeStateAndAvailableQuota() throws Exception {
        UUID passenger = UUID.randomUUID();
        UUID id = fixture(passenger, "SINGLE_JOURNEY", 1, "COMPRADO", null, null, NOW);
        mvc.perform(get(PATH).header("Authorization", bearer(passenger)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ticketId").value(id.toString()))
                .andExpect(jsonPath("$[0].ticketTypeId").isNotEmpty())
                .andExpect(jsonPath("$[0].ticketTypeName").value("Test SINGLE_JOURNEY"))
                .andExpect(jsonPath("$[0].state").value("COMPRADO"))
                .andExpect(jsonPath("$[0].remainingJourneys").value(1))
                .andExpect(jsonPath("$[0].expiresAt").value(NOW.plus(365, ChronoUnit.DAYS).toString()));
    }

    @Test
    void newTimePass_LeavesActivationExpiryAndJourneyCountNull() throws Exception {
        UUID passenger = UUID.randomUUID();
        fixture(passenger, "DAILY_24H", null, "COMPRADO", null, null, Instant.now());
        JsonNode body = json(mvc.perform(get(PATH).header("Authorization", bearer(passenger)))
                .andExpect(status().isOk()).andReturn());
        assertEquals(1, body.size());
        assertTrue(body.get(0).get("remainingJourneys").isNull());
        assertTrue(body.get(0).get("firstValidatedAt").isNull());
        assertTrue(body.get(0).get("expiresAt").isNull());
    }

    @Test
    void previouslyValidatedTicket_ReturnsPersistedStateAndActualValidity() throws Exception {
        UUID passenger = UUID.randomUUID();
        Instant first = NOW.minus(1, ChronoUnit.HOURS);
        Instant expiry = first.plus(24, ChronoUnit.HOURS);
        fixture(passenger, "DAILY_24H", null, "ATIVO", first, expiry, Instant.now());
        JsonNode ticket = json(mvc.perform(get(PATH).header("Authorization", bearer(passenger)))
                .andExpect(status().isOk()).andReturn()).get(0);
        assertEquals("ATIVO", ticket.path("state").asText());
        assertEquals(first, Instant.parse(ticket.path("firstValidatedAt").asText()));
        assertEquals(expiry, Instant.parse(ticket.path("expiresAt").asText()));
    }

    @Test
    void elapsedJourneyWithoutStoredExpiry_ProjectsExpiryWithoutChangingDatabase() throws Exception {
        UUID passenger = UUID.randomUUID();
        Instant issued = NOW.minus(365, ChronoUnit.DAYS);
        UUID id = fixture(passenger, "TEN_JOURNEYS", 10, "COMPRADO", null, null, issued);

        JsonNode ticket = json(mvc.perform(get(PATH).header("Authorization", bearer(passenger)))
                .andExpect(status().isOk()).andReturn()).get(0);
        assertEquals("EXPIRADO", ticket.path("state").asText());
        assertEquals(NOW, Instant.parse(ticket.path("expiresAt").asText()));
        assertEquals(10, ticket.path("remainingJourneys").asInt());
        var stored = jdbc.queryForMap("SELECT state, expires_at, updated_at FROM tickets WHERE id = ?", id);
        assertEquals("COMPRADO", stored.get("state"));
        assertNull(stored.get("expires_at"));
        assertEquals(Timestamp.from(issued), stored.get("updated_at"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ATIVO", "CANCELADO", "ESGOTADO", "EXPIRADO"})
    void elapsedStoredWindow_ProjectsExpiryButPreservesTerminalStates(String state) throws Exception {
        UUID passenger = UUID.randomUUID();
        Instant first = NOW.minus(30, ChronoUnit.DAYS);
        boolean exhausted = "ESGOTADO".equals(state);
        UUID id = fixture(passenger, exhausted ? "SINGLE_JOURNEY" : "MONTHLY_PASS",
                exhausted ? 0 : null, state, first, NOW, first);
        String expected = "ATIVO".equals(state) ? "EXPIRADO" : state;

        mvc.perform(get(PATH).header("Authorization", bearer(passenger)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].state").value(expected));
        assertEquals(state, jdbc.queryForObject("SELECT state FROM tickets WHERE id = ?", String.class, id));
    }

    @Test
    void listing_IsNewestFirst() throws Exception {
        UUID passenger = UUID.randomUUID();
        UUID oldest = fixture(passenger, "SINGLE_JOURNEY", 1, "COMPRADO", null, null,
                Instant.parse("2026-11-18T00:00:00Z"));
        UUID newest = fixture(passenger, "TEN_JOURNEYS", 10, "COMPRADO", null, null,
                Instant.parse("2026-11-20T00:00:00Z"));
        JsonNode body = json(mvc.perform(get(PATH).header("Authorization", bearer(passenger)))
                .andExpect(status().isOk()).andReturn());
        assertEquals(newest.toString(), body.get(0).path("ticketId").asText());
        assertEquals(oldest.toString(), body.get(1).path("ticketId").asText());
    }

    @Test
    void listing_DoesNotExposeOwnerOrPaymentFieldsOrModifyTicket() throws Exception {
        UUID passenger = UUID.randomUUID();
        UUID id = fixture(passenger, "SINGLE_JOURNEY", 1, "COMPRADO", null, null, Instant.now());
        Timestamp before = jdbc.queryForObject("SELECT updated_at FROM tickets WHERE id = ?",
                Timestamp.class, id);
        for (int attempt = 0; attempt < 2; attempt++) {
            mvc.perform(get(PATH).header("Authorization", bearer(passenger)))
                    .andExpect(status().isOk())
                    .andExpect(content().string(not(containsString("passengerId"))))
                    .andExpect(content().string(not(containsString("paymentOperationId"))))
                    .andExpect(content().string(not(containsString("paymentReference"))));
        }
        Timestamp after = jdbc.queryForObject("SELECT updated_at FROM tickets WHERE id = ?",
                Timestamp.class, id);
        assertEquals(before, after);
    }

    @Test
    void unauthenticated_Returns401BeforeDatabaseAccess() throws Exception {
        mvc.perform(get(PATH).param("passengerId", UUID.randomUUID().toString()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
        verify(core, never()).validate(anyString(), nullable(String.class));
    }

    @Test
    void malformedJwt_Returns401WithoutCoreLookup() throws Exception {
        mvc.perform(get(PATH).header("Authorization", "Bearer invalid.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("INVALID_TOKEN"));
        verify(core, never()).validate(anyString(), nullable(String.class));
    }

    @Test
    void authenticatedStaff_IsForbidden() throws Exception {
        UUID staff = UUID.randomUUID();
        String jwt = token(staff, "staff");
        when(core.validate(eq(jwt), isNull())).thenReturn(new CoreIdentityClient.CoreUser(staff, "staff"));
        mvc.perform(get(PATH).header("Authorization", "Bearer " + jwt))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    @Test
    void revokedJwtByCore_Returns401() throws Exception {
        UUID passenger = UUID.randomUUID();
        String jwt = token(passenger, "passenger");
        when(core.validate(eq(jwt), isNull())).thenThrow(new CoreIdentityClient.CoreInvalidTokenException());
        mvc.perform(get(PATH).header("Authorization", "Bearer " + jwt))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("INVALID_TOKEN"));
    }

    @Test
    void unavailableCore_Returns503RatherThanExposingTickets() throws Exception {
        UUID passenger = UUID.randomUUID();
        String jwt = token(passenger, "passenger");
        when(core.validate(eq(jwt), isNull())).thenThrow(new CoreIdentityClient.CoreUnavailableException());
        mvc.perform(get(PATH).header("Authorization", "Bearer " + jwt))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error.code").value("AUTH_SERVICE_UNAVAILABLE"));
    }

    @Test
    void jwtSubMismatchesCoreIdentity_Returns401() throws Exception {
        UUID passenger = UUID.randomUUID();
        String jwt = token(passenger, "passenger");
        when(core.validate(eq(jwt), isNull()))
                .thenReturn(new CoreIdentityClient.CoreUser(UUID.randomUUID(), "passenger"));
        mvc.perform(get(PATH).header("Authorization", "Bearer " + jwt))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("INVALID_TOKEN"));
    }

    private static String token(UUID id, String role) {
        Instant now = Instant.now();
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder().subject(id.toString()).claim("role", role).claim("ver", 0)
                .issuedAt(Date.from(now.minusSeconds(120)))
                .expiration(Date.from(now.plusSeconds(3600)))
                .signWith(key).compact();
    }

    private String bearer(UUID passengerId) {
        String jwt = token(passengerId, "passenger");
        when(core.validate(eq(jwt), isNull()))
                .thenReturn(new CoreIdentityClient.CoreUser(passengerId, "passenger"));
        return "Bearer " + jwt;
    }

    private JsonNode json(MvcResult response) throws Exception {
        return mapper.readTree(response.getResponse().getContentAsString());
    }

    private static boolean hasTicket(JsonNode array, UUID id) {
        for (JsonNode node : array) {
            if (id.toString().equals(node.path("ticketId").asText())) {
                return true;
            }
        }
        return false;
    }

    /** Test-only rows in the real PostgreSQL migration schema; no production prices assumed. */
    private UUID fixture(UUID passenger, String typeCode, Integer remaining, String state,
            Instant firstValidation, Instant expires, Instant createdAt) {
        UUID ticketTypeId = UUID.randomUUID();
        UUID purchaseId = UUID.randomUUID();
        UUID ticketId = UUID.randomUUID();
        // An exhausted ticket still belongs to a type with a positive journey limit.
        Integer journeyLimit = Integer.valueOf(0).equals(remaining) ? Integer.valueOf(1) : remaining;
        jdbc.update("""
                INSERT INTO ticket_types (id, code, name, price_amount, currency_code,
                                         journey_limit, validity_policy, is_available)
                VALUES (?, ?, ?, ?, 'EUR', ?, 'FIRST_ACCEPTED_VALIDATION', TRUE)
                """, ticketTypeId, "T-" + ticketTypeId, "Test " + typeCode,
                new BigDecimal("2.50"), journeyLimit);
        jdbc.update("""
                INSERT INTO purchases (id, passenger_id, ticket_type_id, idempotency_key,
                                       request_fingerprint, status, amount_snapshot,
                                       currency_snapshot, payment_operation_id)
                VALUES (?, ?, ?, ?, ?, 'COMPLETED', 2.50, 'EUR', ?)
                """, purchaseId, passenger, ticketTypeId, "list-" + UUID.randomUUID(),
                "0".repeat(64), UUID.randomUUID());
        jdbc.update("""
                INSERT INTO tickets (id, purchase_id, ticket_type_id, passenger_id, state,
                                     remaining_journeys, first_validated_at, expires_at,
                                     created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, ticketId, purchaseId, ticketTypeId, passenger, state, remaining,
                firstValidation == null ? null : Timestamp.from(firstValidation),
                expires == null ? null : Timestamp.from(expires),
                Timestamp.from(createdAt), Timestamp.from(createdAt));
        return ticketId;
    }
}
