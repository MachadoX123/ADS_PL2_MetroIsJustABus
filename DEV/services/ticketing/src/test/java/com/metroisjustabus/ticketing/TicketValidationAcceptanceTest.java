package com.metroisjustabus.ticketing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** TVL-01 uses the real Ticketing API and database with a controlled Core HTTP boundary. */
@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "jwt.secret=" + TicketValidationAcceptanceTest.TEST_JWT_SECRET)
class TicketValidationAcceptanceTest {

    static final String TEST_JWT_SECRET = "0123456789abcdef0123456789abcdef";

    private static final String VALIDATIONS = "/api/v1/ticketing/validations";
    private static final String MY_TICKETS = "/api/v1/ticketing/tickets";
    private static final UUID OPERATOR_ID = UUID.randomUUID();
    private static final UUID PASSENGER_ID = UUID.randomUUID();
    private static final String PASSENGER_TOKEN = fixtureToken(PASSENGER_ID, "passenger");
    private static final UUID PLANNED_TRIP_ID = UUID.randomUUID();
    private static final UUID OCCURRENCE_ID = UUID.randomUUID();
    private static final UUID UNAVAILABLE_TRIP_ID = UUID.randomUUID();
    private static final LocalDate SERVICE_DATE = LocalDate.now(ZoneId.of("Europe/Lisbon"));

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("ticketing_db")
            .withUsername("mjb")
            .withPassword("mjb_test_password");

    private static HttpServer core;

    private final MockMvc mockMvc;
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    @Autowired
    TicketValidationAcceptanceTest(MockMvc mockMvc, JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.mockMvc = mockMvc;
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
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
    void validate_EligibleSingleJourney_RecordsAcceptanceAndExhaustsTicket() throws Exception {
        UUID ticketId = insertIssuedSingleJourney();
        var response = mockMvc.perform(post(VALIDATIONS)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffFixtureToken())
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "ticketId", ticketId,
                                "plannedTripId", PLANNED_TRIP_ID,
                                "serviceDate", SERVICE_DATE.toString()))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.outcome").value("ACCEPTED"))
                .andExpect(jsonPath("$.ticketId").value(ticketId.toString()))
                .andExpect(jsonPath("$.occurrenceId").value(OCCURRENCE_ID.toString()))
                .andReturn().getResponse();

        var body = objectMapper.readTree(response.getContentAsByteArray());
        UUID validationId = UUID.fromString(body.path("validationId").asText());
        Instant responseInstant = Instant.parse(body.path("validatedAt").asText());

        var storedValidations = jdbc.query("""
                SELECT id, occurrence_id, validated_at, outcome
                FROM ticket_validations WHERE ticket_id = ?
                """, (row, index) -> new StoredValidation(
                        row.getObject("id", UUID.class),
                        row.getObject("occurrence_id", UUID.class),
                        row.getObject("validated_at", OffsetDateTime.class).toInstant(),
                        row.getString("outcome")), ticketId);
        assertEquals(1, storedValidations.size());
        StoredValidation stored = storedValidations.getFirst();
        assertEquals(validationId, stored.id());
        assertEquals(OCCURRENCE_ID, stored.occurrenceId());
        assertEquals("ACCEPTED", stored.outcome());
        assertTrue(Duration.between(stored.validatedAt(), responseInstant).abs().toNanos() <= 1_000,
                "History and response must describe the same time at PostgreSQL precision");

        var ticket = jdbc.queryForMap("SELECT state, remaining_journeys FROM tickets WHERE id = ?", ticketId);
        assertEquals("ESGOTADO", ticket.get("state"));
        assertEquals(0, ticket.get("remaining_journeys"));
        assertEquals(OCCURRENCE_ID, jdbc.queryForObject(
                "SELECT occurrence_id FROM validation_event_outbox WHERE id = ?", UUID.class, validationId));
    }

    @Test
    void validate_SameKeyAndPayload_ReturnsOriginalAcceptance() throws Exception {
        UUID ticketId = insertIssuedSingleJourney();
        String key = UUID.randomUUID().toString();

        var first = mockMvc.perform(staffRequest(ticketId, PLANNED_TRIP_ID, key))
                .andExpect(status().isCreated()).andReturn().getResponse();
        var replay = mockMvc.perform(staffRequest(ticketId, PLANNED_TRIP_ID, key))
                .andExpect(status().isOk()).andReturn().getResponse();

        assertEquals(objectMapper.readTree(first.getContentAsByteArray()),
                objectMapper.readTree(replay.getContentAsByteArray()));
        assertEquals(1L, historyCount(ticketId));
    }

    @Test
    void validate_SameKeyAndChangedPayload_ReturnsConflict() throws Exception {
        UUID ticketId = insertIssuedSingleJourney();
        String key = UUID.randomUUID().toString();
        mockMvc.perform(staffRequest(ticketId, PLANNED_TRIP_ID, key))
                .andExpect(status().isCreated());

        mockMvc.perform(staffRequest(ticketId, UNAVAILABLE_TRIP_ID, key))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("IDEMPOTENCY_KEY_REUSED"));

        assertEquals(1L, historyCount(ticketId));
    }

    @Test
    void validate_SameOccurrenceWithNewKey_ReturnsConflict() throws Exception {
        UUID ticketId = insertIssuedSingleJourney();
        mockMvc.perform(staffRequest(ticketId, PLANNED_TRIP_ID, UUID.randomUUID().toString()))
                .andExpect(status().isCreated());

        mockMvc.perform(staffRequest(ticketId, PLANNED_TRIP_ID, UUID.randomUUID().toString()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("TICKET_ALREADY_USED_ON_OCCURRENCE"));

        assertEquals(1L, historyCount(ticketId));
    }

    @Test
    void validate_UnknownTicket_ReturnsNotFound() throws Exception {
        mockMvc.perform(staffRequest(UUID.randomUUID(), PLANNED_TRIP_ID, UUID.randomUUID().toString()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("TICKET_NOT_FOUND"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-02-30", "28/11/2026"})
    void validate_InvalidServiceDate_ReturnsBadRequest(String invalidDate) throws Exception {
        mockMvc.perform(validationRequest(UUID.randomUUID(), PLANNED_TRIP_ID, invalidDate)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffFixtureToken())
                        .header("Idempotency-Key", UUID.randomUUID().toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void validate_MissingIdempotencyKey_ReturnsBadRequest() throws Exception {
        mockMvc.perform(validationRequest(UUID.randomUUID(), PLANNED_TRIP_ID, SERVICE_DATE.toString())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffFixtureToken()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void validate_AnonymousRequest_ReturnsUnauthorized() throws Exception {
        mockMvc.perform(validationRequest(UUID.randomUUID(), PLANNED_TRIP_ID, SERVICE_DATE.toString())
                        .header("Idempotency-Key", UUID.randomUUID().toString()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }

    @Test
    void validate_PassengerRequest_ReturnsForbidden() throws Exception {
        mockMvc.perform(validationRequest(UUID.randomUUID(), PLANNED_TRIP_ID, SERVICE_DATE.toString())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + PASSENGER_TOKEN)
                        .header("Idempotency-Key", UUID.randomUUID().toString()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    @Test
    void validate_ExpiredTicket_ReturnsReasonAndPreservesJourney() throws Exception {
        UUID ticketId = insertIssuedSingleJourney();
        jdbc.update("UPDATE tickets SET expires_at = ? WHERE id = ?",
                Timestamp.from(Instant.now().minusSeconds(60)), ticketId);

        mockMvc.perform(staffRequest(ticketId, PLANNED_TRIP_ID, UUID.randomUUID().toString()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("TICKET_EXPIRED"));

        assertUnconsumed(ticketId);
    }

    @Test
    void validate_ElapsedJourneyWithoutStoredExpiry_RejectsWithoutHistoryOrEvent() throws Exception {
        UUID ticketId = insertIssuedSingleJourney();
        jdbc.update("UPDATE tickets SET created_at = ? WHERE id = ?",
                Timestamp.from(Instant.now().minus(366, ChronoUnit.DAYS)), ticketId);
        Long eventsBefore = jdbc.queryForObject("SELECT COUNT(*) FROM validation_event_outbox", Long.class);

        mockMvc.perform(staffRequest(ticketId, PLANNED_TRIP_ID, UUID.randomUUID().toString()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("TICKET_EXPIRED"));

        assertUnconsumed(ticketId);
        assertEquals(eventsBefore, jdbc.queryForObject("SELECT COUNT(*) FROM validation_event_outbox", Long.class));
    }

    @Test
    void validate_MonthlyPass_ActivatesAndStagesOneEvent() throws Exception {
        UUID ticketId = insertIssuedTicket(UUID.randomUUID(), "MONTHLY_PASS");
        String key = UUID.randomUUID().toString();
        var accepted = mockMvc.perform(staffRequest(ticketId, PLANNED_TRIP_ID, key))
                .andExpect(status().isCreated()).andReturn().getResponse();
        var body = objectMapper.readTree(accepted.getContentAsByteArray());
        Instant validatedAt = Instant.parse(body.path("validatedAt").asText());
        UUID validationId = UUID.fromString(body.path("validationId").asText());
        mockMvc.perform(staffRequest(ticketId, PLANNED_TRIP_ID, key)).andExpect(status().isOk());

        var ticket = jdbc.queryForMap("SELECT state, first_validated_at, expires_at FROM tickets WHERE id = ?", ticketId);
        assertEquals("ATIVO", ticket.get("state"));
        assertEquals(Timestamp.from(validatedAt), ticket.get("first_validated_at"));
        assertEquals(Timestamp.from(validatedAt.plus(30, ChronoUnit.DAYS)), ticket.get("expires_at"));
        assertEquals(1L, historyCount(ticketId));
        assertEquals(OCCURRENCE_ID, jdbc.queryForObject(
                "SELECT occurrence_id FROM validation_event_outbox WHERE id = ?", UUID.class, validationId));
    }

    @Test
    void validate_CoreOccurrenceUnavailable_ReturnsServiceUnavailableAndPreservesJourney() throws Exception {
        UUID ticketId = insertIssuedSingleJourney();

        mockMvc.perform(staffRequest(ticketId, UNAVAILABLE_TRIP_ID, UUID.randomUUID().toString()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error.code").value("CORE_OCCURRENCE_UNAVAILABLE"));

        assertUnconsumed(ticketId);
    }

    @Test
    void validate_PassengerReadsTicketAfterAcceptance_SeesUpdatedBalanceAndState() throws Exception {
        UUID ticketId = insertIssuedSingleJourney(PASSENGER_ID);

        mockMvc.perform(get(MY_TICKETS).header(HttpHeaders.AUTHORIZATION, "Bearer " + PASSENGER_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ticketId").value(ticketId.toString()))
                .andExpect(jsonPath("$[0].state").value("COMPRADO"))
                .andExpect(jsonPath("$[0].remainingJourneys").value(1));

        var accepted = mockMvc.perform(staffRequest(ticketId, PLANNED_TRIP_ID, UUID.randomUUID().toString()))
                .andExpect(status().isCreated())
                .andReturn().getResponse();
        String validatedAt = objectMapper.readTree(accepted.getContentAsByteArray()).path("validatedAt").asText();

        mockMvc.perform(get(MY_TICKETS).header(HttpHeaders.AUTHORIZATION, "Bearer " + PASSENGER_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ticketId").value(ticketId.toString()))
                .andExpect(jsonPath("$[0].state").value("ESGOTADO"))
                .andExpect(jsonPath("$[0].remainingJourneys").value(0))
                .andExpect(jsonPath("$[0].firstValidatedAt").value(validatedAt));
    }

    private MockHttpServletRequestBuilder staffRequest(UUID ticketId, UUID tripId, String key) throws Exception {
        return validationRequest(ticketId, tripId, SERVICE_DATE.toString())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + staffFixtureToken())
                .header("Idempotency-Key", key);
    }

    private MockHttpServletRequestBuilder validationRequest(UUID ticketId, UUID tripId, String date) throws Exception {
        return post(VALIDATIONS).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "ticketId", ticketId, "plannedTripId", tripId, "serviceDate", date)));
    }

    private void assertUnconsumed(UUID ticketId) {
        var ticket = jdbc.queryForMap("SELECT state, remaining_journeys FROM tickets WHERE id = ?", ticketId);
        assertEquals("COMPRADO", ticket.get("state"));
        assertEquals(1, ticket.get("remaining_journeys"));
        assertEquals(0L, historyCount(ticketId));
    }

    private long historyCount(UUID ticketId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM ticket_validations WHERE ticket_id = ?", Long.class, ticketId);
    }

    private UUID insertIssuedSingleJourney() {
        return insertIssuedSingleJourney(UUID.randomUUID());
    }

    private UUID insertIssuedSingleJourney(UUID passengerId) {
        return insertIssuedTicket(passengerId, "SINGLE_JOURNEY");
    }

    private UUID insertIssuedTicket(UUID passengerId, String typeCode) {
        UUID purchaseId = jdbc.queryForObject("""
                INSERT INTO purchases (passenger_id, ticket_type_id, idempotency_key, request_fingerprint,
                                       status, amount_snapshot, currency_snapshot, payment_operation_id)
                SELECT ?, id, ?, ?, 'COMPLETED', price_amount, currency_code, ?
                FROM ticket_types WHERE code = ? AND is_available
                RETURNING id
                """, UUID.class, passengerId, UUID.randomUUID().toString(), "0".repeat(64), UUID.randomUUID(), typeCode);
        UUID ticketId = jdbc.queryForObject("""
                INSERT INTO tickets (purchase_id, ticket_type_id, passenger_id, state, remaining_journeys)
                SELECT p.id, p.ticket_type_id, p.passenger_id, 'COMPRADO', tt.journey_limit
                FROM purchases p JOIN ticket_types tt ON tt.id = p.ticket_type_id WHERE p.id = ?
                RETURNING id
                """, UUID.class, purchaseId);
        assertNotNull(ticketId);
        return ticketId;
    }

    private static String staffFixtureToken() {
        return fixtureToken(OPERATOR_ID, "staff");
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
                respondJson(exchange, "GET", """
                        {"id":"%s","role":"%s"}
                        """.formatted(passenger ? PASSENGER_ID : OPERATOR_ID, passenger ? "passenger" : "staff"));
            });
            String occurrencePath = "/api/v1/trip-occurrences/" + PLANNED_TRIP_ID + "/" + SERVICE_DATE;
            server.createContext(occurrencePath, exchange -> {
                Instant departure = Instant.now();
                respondJson(exchange, "PUT", """
                        {"occurrenceId":"%s","plannedTripId":"%s","serviceDate":"%s",
                         "scheduledDeparture":"%s","scheduledArrival":"%s"}
                        """.formatted(OCCURRENCE_ID, PLANNED_TRIP_ID, SERVICE_DATE, departure,
                        departure.plusSeconds(1800)));
            });
            String unavailablePath = "/api/v1/trip-occurrences/" + UNAVAILABLE_TRIP_ID + "/" + SERVICE_DATE;
            server.createContext(unavailablePath, exchange -> {
                try {
                    exchange.sendResponseHeaders(503, -1);
                } finally {
                    exchange.close();
                }
            });
            server.start();
            return server;
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static void respondJson(HttpExchange exchange, String method, String json) throws IOException {
        try {
            if (!method.equals(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }
            byte[] response = json.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE);
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
        } finally {
            exchange.close();
        }
    }

    private record StoredValidation(UUID id, UUID occurrenceId, Instant validatedAt, String outcome) {}
}
