package com.metroisjustabus.ticketing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(scripts = "/db/fixtures/ticket_types.sql")
@TestPropertySource(properties = "jwt.secret=" + ValidationActivityIntegrationTest.TEST_JWT_SECRET)
class ValidationActivityIntegrationTest {
    static final String TEST_JWT_SECRET = "0123456789abcdef0123456789abcdef";
    private static final String REPORT = "/api/v1/ticketing/staff/validation-activity";
    private static final String LINE_PATH = "/api/v1/staff/lines/";
    private static final String CORRELATION_ID = "rf052-report-test";
    private static final Instant FROM = Instant.parse("2026-12-01T00:00:00Z");
    private static final Instant TO = Instant.parse("2026-12-04T00:00:00Z");
    private static final UUID STAFF = UUID.randomUUID();
    private static final UUID PASSENGER = UUID.randomUUID();
    private static final UUID LINE = UUID.randomUUID();
    private static final UUID TRIP = UUID.randomUUID();
    private static final UUID RETIRED_TRIP = UUID.randomUUID();
    private static final AtomicReference<LookupReply> LOOKUP = new AtomicReference<>();
    private static final AtomicReference<LookupRequest> LAST_LOOKUP = new AtomicReference<>();
    private static final AtomicInteger LOOKUPS = new AtomicInteger();
    private static String staffToken;
    private static String passengerToken;
    private static HttpServer core;

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("ticketing_db").withUsername("mjb").withPassword("mjb_test_password");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("DB_HOST", POSTGRES::getHost);
        registry.add("DB_PORT", () -> POSTGRES.getMappedPort(5432));
        registry.add("DB_NAME", POSTGRES::getDatabaseName);
        registry.add("DB_USER", POSTGRES::getUsername);
        registry.add("DB_PASSWORD", POSTGRES::getPassword);
        core = startCoreFixture();
        registry.add("CORE_BASE_URL", () -> "http://127.0.0.1:" + core.getAddress().getPort());
    }

    @AfterAll
    static void stopCore() {
        if (core != null) {
            core.stop(0);
        }
    }

    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mvc;

    @BeforeEach
    void resetCoreFixture() {
        staffToken = authorization(STAFF, "staff");
        passengerToken = authorization(PASSENGER, "passenger");
        LOOKUP.set(new LookupReply(200, """
                [{"id":"%s","label":"Weekday — Trip 1","isActive":true},
                 {"id":"%s","label":"Historic — Trip 2","isActive":false}]
                """.formatted(TRIP, RETIRED_TRIP)));
        LAST_LOOKUP.set(null);
        LOOKUPS.set(0);
    }

    @Test
    void getReport_combinedFiltersAndTiedTimes_preservesBoundariesOrderAndFullTotals() throws Exception {
        String code = "TEN_JOURNEYS";
        UUID type = typeId(code);
        UUID firstTicket = issueTicket(type);
        UUID secondTicket = issueTicket(type);
        Instant tiedTime = FROM.plusSeconds(86400 + 1800);
        UUID atStart = recordValidation(101, firstTicket, TRIP, FROM);
        UUID earlierTie = recordValidation(102, firstTicket, TRIP, tiedTime);
        UUID laterTie = recordValidation(103, secondTicket, TRIP, tiedTime);
        recordValidation(104, firstTicket, TRIP, FROM.minusSeconds(1));
        recordValidation(105, firstTicket, TRIP, TO);
        recordValidation(106, firstTicket, RETIRED_TRIP, tiedTime);
        recordValidation(107, secondTicket, UUID.randomUUID(), tiedTime);
        recordValidation(108, issueTicket(typeId("SINGLE_JOURNEY")), TRIP, tiedTime);

        var expectedOrder = List.of(laterTie, earlierTie, atStart);
        for (int page = 0; page < expectedOrder.size(); page++) {
            mvc.perform(reportPage(page, type)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.items.length()").value(1))
                    .andExpect(jsonPath("$.items[0].validationId").value(expectedOrder.get(page).toString()))
                    .andExpect(jsonPath("$.items[0].plannedTripId").value(TRIP.toString()))
                    .andExpect(jsonPath("$.items[0].validatedAt").value((page == 2 ? FROM : tiedTime).toString()))
                    .andExpect(jsonPath("$.items[0].serviceDate").value(page == 2 ? "2026-12-01" : "2026-12-02"))
                    .andExpect(jsonPath("$.items[0].ticketTypeId").value(type.toString()))
                    .andExpect(jsonPath("$.items[0].ticketTypeCode").value(code))
                    .andExpect(jsonPath("$.items[0].ticketId").doesNotExist())
                    .andExpect(jsonPath("$.items[0].operatorId").doesNotExist())
                    .andExpect(jsonPath("$.items[0].passengerId").doesNotExist())
                    .andExpect(jsonPath("$.page").value(page))
                    .andExpect(jsonPath("$.size").value(1))
                    .andExpect(jsonPath("$.totalValidations").value(3))
                    .andExpect(jsonPath("$.distinctTickets").value(2));
        }

        mvc.perform(reportPage(9, type)).andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.totalValidations").value(3))
                .andExpect(jsonPath("$.distinctTickets").value(2));
        assertEquals(new LookupRequest(LINE_PATH + LINE + "/planned-trips", staffToken, CORRELATION_ID),
                LAST_LOOKUP.get());
    }

    @Test
    void getReport_retiredTripAndEmptyIntersection_returnsHistoricalAndEmptyPages() throws Exception {
        UUID ticket = issueTicket(typeId("TEN_JOURNEYS"));
        UUID validation = recordValidation(120, ticket, RETIRED_TRIP, FROM);
        mvc.perform(report().param("lineId", LINE.toString())).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].validationId").value(validation.toString()))
                .andExpect(jsonPath("$.size").value(50))
                .andExpect(jsonPath("$.totalValidations").value(1));

        var emptyQueries = List.of(
                authorized(TO, TO.plusSeconds(60)).param("lineId", LINE.toString()),
                report().param("lineId", LINE.toString()).param("plannedTripId", UUID.randomUUID().toString()),
                report().param("plannedTripId", UUID.randomUUID().toString()));
        for (var empty : emptyQueries) {
            mvc.perform(empty).andExpect(status().isOk())
                    .andExpect(jsonPath("$.items.length()").value(0))
                    .andExpect(jsonPath("$.totalValidations").value(0))
                    .andExpect(jsonPath("$.distinctTickets").value(0));
        }
        LOOKUP.set(new LookupReply(200, "[]"));
        mvc.perform(report().param("lineId", LINE.toString())).andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.totalValidations").value(0))
                .andExpect(jsonPath("$.distinctTickets").value(0));
    }

    @Test
    void getReport_invalidParameters_returnsBadRequestBeforeLookingUpLine() throws Exception {
        for (var invalid : List.of(
                authorized(TO, FROM), authorized(FROM, FROM),
                get(REPORT).header(HttpHeaders.AUTHORIZATION, staffToken).param("to", TO.toString()),
                get(REPORT).header(HttpHeaders.AUTHORIZATION, staffToken)
                        .param("from", "yesterday").param("to", TO.toString()),
                report().param("plannedTripId", "not-a-uuid"),
                report().param("ticketTypeId", "not-a-uuid"),
                report().param("page", "-1"), report().param("size", "0"), report().param("size", "101"))) {
            mvc.perform(invalid.param("lineId", LINE.toString())).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        }
        assertEquals(0, LOOKUPS.get());
    }

    @Test
    void getReport_failedLineLookup_returns503AndDistinguishesUnknownLine() throws Exception {
        for (var failure : List.of(new LookupReply(502, "{}"), new LookupReply(200, "[{}]"),
                new LookupReply(200, "null"))) {
            LOOKUP.set(failure);
            mvc.perform(report().param("lineId", LINE.toString())).andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.error.code").value("LINE_LOOKUP_UNAVAILABLE"))
                    .andExpect(jsonPath("$.items").doesNotExist());
        }
        LOOKUP.set(new LookupReply(404, "{}"));
        mvc.perform(report().param("lineId", LINE.toString())).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("LINE_NOT_FOUND"));

        var before = LOOKUPS.get();
        mvc.perform(report().param("plannedTripId", TRIP.toString())).andExpect(status().isOk());
        assertEquals(before, LOOKUPS.get());
    }

    @Test
    void getReport_guestAndPassenger_enforcesStaffAccess() throws Exception {
        mvc.perform(get(REPORT)).andExpect(status().isUnauthorized());
        mvc.perform(get(REPORT).header(HttpHeaders.AUTHORIZATION, passengerToken)
                        .param("from", FROM.toString()).param("to", TO.toString()))
                .andExpect(status().isForbidden());
        assertEquals(0, LOOKUPS.get());
    }

    private String authorization(UUID id, String role) {
        return "Bearer " + Jwts.builder().subject(id.toString()).claim("role", role).claim("ver", 0)
                .issuedAt(Date.from(Instant.now())).expiration(Date.from(Instant.now().plusSeconds(120)))
                .signWith(Keys.hmacShaKeyFor(TEST_JWT_SECRET.getBytes(StandardCharsets.UTF_8))).compact();
    }

    private MockHttpServletRequestBuilder reportPage(int page, UUID type) {
        return report().param("lineId", LINE.toString()).param("plannedTripId", TRIP.toString())
                .param("ticketTypeId", type.toString()).param("page", String.valueOf(page)).param("size", "1");
    }

    private MockHttpServletRequestBuilder report() {
        return authorized(FROM, TO);
    }

    private MockHttpServletRequestBuilder authorized(Instant from, Instant to) {
        return get(REPORT).header(HttpHeaders.AUTHORIZATION, staffToken).header("X-Correlation-ID", CORRELATION_ID)
                .param("from", from.toString()).param("to", to.toString());
    }

    private UUID typeId(String code) {
        return jdbc.queryForObject("SELECT id FROM ticket_types WHERE code = ?", UUID.class, code);
    }

    private UUID issueTicket(UUID type) {
        UUID purchase = jdbc.queryForObject("""
                INSERT INTO purchases (passenger_id, ticket_type_id, idempotency_key, request_fingerprint,
                                       status, amount_snapshot, currency_snapshot, payment_operation_id)
                SELECT ?, id, ?, 'report-fixture', 'COMPLETED', price_amount, currency_code, ?
                FROM ticket_types WHERE id = ?
                RETURNING id
                """, UUID.class, PASSENGER, UUID.randomUUID().toString(), UUID.randomUUID(), type);
        return jdbc.queryForObject("""
                INSERT INTO tickets (purchase_id, ticket_type_id, passenger_id)
                VALUES (?, ?, ?) RETURNING id
                """, UUID.class, purchase, type, PASSENGER);
    }

    private UUID recordValidation(long rank, UUID ticket, UUID trip, Instant at) {
        UUID id = new UUID(0, rank);
        jdbc.update("""
                INSERT INTO ticket_validations (id, ticket_id, occurrence_id, planned_trip_id, service_date,
                                                operator_id, idempotency_key, validated_at, outcome)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'ACCEPTED')
                """, id, ticket, UUID.randomUUID(), trip, LocalDate.ofInstant(at, ZoneOffset.UTC), STAFF,
                UUID.randomUUID().toString(), OffsetDateTime.ofInstant(at, ZoneOffset.UTC));
        return id;
    }

    private static HttpServer startCoreFixture() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/api/v1/auth/me", exchange -> {
                String authorization = exchange.getRequestHeaders().getFirst(HttpHeaders.AUTHORIZATION);
                if (staffToken.equals(authorization)) {
                    reply(exchange, 200, "{\"id\":\"%s\",\"role\":\"staff\"}".formatted(STAFF));
                } else if (passengerToken.equals(authorization)) {
                    reply(exchange, 200, "{\"id\":\"%s\",\"role\":\"passenger\"}".formatted(PASSENGER));
                } else {
                    reply(exchange, 401, "{}");
                }
            });
            server.createContext(LINE_PATH, exchange -> {
                LOOKUPS.incrementAndGet();
                LAST_LOOKUP.set(new LookupRequest(exchange.getRequestURI().getPath(),
                        exchange.getRequestHeaders().getFirst(HttpHeaders.AUTHORIZATION),
                        exchange.getRequestHeaders().getFirst("X-Correlation-ID")));
                LookupReply response = LOOKUP.get();
                reply(exchange, response.status(), response.body());
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void reply(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set(HttpHeaders.CONTENT_TYPE, "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (var stream = exchange.getResponseBody()) {
            stream.write(bytes);
        }
    }

    private record LookupReply(int status, String body) { }
    private record LookupRequest(String path, String authorization, String correlationId) { }
}
