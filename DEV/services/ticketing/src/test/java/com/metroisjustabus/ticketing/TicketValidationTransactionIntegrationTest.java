package com.metroisjustabus.ticketing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.metroisjustabus.ticketing.api.TicketingApiException;
import com.metroisjustabus.ticketing.ticket.Ticket;
import com.metroisjustabus.ticketing.ticket.TicketRepository;
import com.metroisjustabus.ticketing.ticket.TicketState;
import com.metroisjustabus.ticketing.validation.CoreTripOccurrenceClient;
import com.metroisjustabus.ticketing.validation.CoreTripOccurrenceClient.Occurrence;
import com.metroisjustabus.ticketing.validation.TicketValidationRepository;
import com.metroisjustabus.ticketing.validation.TicketValidationService;
import com.metroisjustabus.ticketing.validation.TicketValidationService.Request;
import com.metroisjustabus.ticketing.validation.TicketValidationService.Result;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Exercises the real Ticketing transaction and PostgreSQL outbox with controlled Core responses. */
@Testcontainers
@SpringBootTest
@ActiveProfiles("test")
class TicketValidationTransactionIntegrationTest {

    private static final Instant NOW = Instant.parse("2026-11-28T23:40:00.123456789Z");
    private static final Instant STORED_INSTANT = Instant.parse("2026-11-28T23:40:00.123456Z");
    private static final LocalDate DATE = LocalDate.of(2026, 11, 28);
    private static final Instant DEPARTURE = Instant.parse("2026-11-28T23:50:00Z");
    private static final Instant ARRIVAL = Instant.parse("2026-11-29T00:15:00Z");
    private static final String JWT = "staff-fixture";
    private static final String TRACE = "validation-fixture";

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("ticketing_db")
            .withUsername("mjb")
            .withPassword("mjb_test_password");

    private final UUID operator = UUID.randomUUID();
    private final UUID occurrence = UUID.randomUUID();

    @Autowired private TicketValidationService validation;
    @Autowired private TicketRepository tickets;
    @Autowired private TicketValidationRepository history;
    @Autowired private JdbcTemplate jdbc;
    @MockBean private CoreTripOccurrenceClient core;
    @MockBean(name = "ticketValidationClock") private Clock clock;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("DB_HOST", POSTGRES::getHost);
        registry.add("DB_PORT", () -> String.valueOf(POSTGRES.getMappedPort(5432)));
        registry.add("DB_NAME", POSTGRES::getDatabaseName);
        registry.add("DB_USER", POSTGRES::getUsername);
        registry.add("DB_PASSWORD", POSTGRES::getPassword);
    }

    @BeforeEach
    void registerFixtures() {
        when(clock.instant()).thenReturn(NOW);
        when(core.resolve(any(UUID.class), eq(DATE), eq(JWT), anyString()))
                .thenAnswer(call -> scheduledOccurrence(occurrence, call.getArgument(0)));
    }

    @Test
    void validate_AcceptedRequest_PersistsOneHistoryAndOutboxEntryAcrossReplay() {
        Request request = request(insertTicket("TEN_JOURNEYS"));
        String key = UUID.randomUUID().toString();

        Result accepted = validation.validate(request, operator, key, JWT, TRACE);
        when(clock.instant()).thenReturn(Instant.parse("2026-11-29T01:00:00Z"));
        Result replay = validation.validate(request, operator, key, JWT, TRACE);

        assertFalse(accepted.replayed());
        assertTrue(replay.replayed());
        assertEquals(accepted.validationId(), replay.validationId());
        assertEquals(STORED_INSTANT, accepted.validatedAt());
        assertEquals(accepted.validatedAt(), replay.validatedAt());
        assertEquals("ACCEPTED", replay.outcome());
        assertEquals(accepted.validationId(),
                history.findByOperatorIdAndIdempotencyKey(operator, key).orElseThrow().getId());
        assertEquals(9, storedTicket(request).getRemainingJourneys());
        assertEquals(1L, historyCount(request.ticketId()));
        assertEquals(1L, eventCount(occurrence));
        assertEquals(accepted.validationId(), jdbc.queryForObject(
                "SELECT id FROM validation_event_outbox WHERE occurrence_id = ?", UUID.class, occurrence));
        assertEquals(TRACE, jdbc.queryForObject(
                "SELECT correlation_id FROM validation_event_outbox WHERE id = ?",
                String.class, accepted.validationId()));
        verify(core, times(1)).resolve(request.plannedTripId(), DATE, JWT, TRACE);
    }

    @ParameterizedTest
    @CsvSource({
        "2026-11-28T23:35:00Z",
        "2026-11-29T00:15:00Z",
        "2026-11-29T00:45:00Z"
    })
    void validate_InsideInclusiveTripWindow_Accepts(String validationTime) {
        Request request = request(insertTicket("SINGLE_JOURNEY"));
        when(clock.instant()).thenReturn(Instant.parse(validationTime));

        Result result = validation.validate(request, operator, UUID.randomUUID().toString(), JWT, TRACE);

        assertEquals("ACCEPTED", result.outcome());
        assertEquals(1L, eventCount(occurrence));
    }

    @ParameterizedTest
    @CsvSource({
        "2026-11-21T23:30:00Z, TRIP_VALIDATION_TOO_EARLY",
        "2026-11-28T09:00:00Z, TRIP_VALIDATION_TOO_EARLY",
        "2026-11-28T23:34:59.999999Z, TRIP_VALIDATION_TOO_EARLY",
        "2026-11-29T00:45:00.000001Z, TRIP_VALIDATION_TOO_LATE",
        "2026-12-05T23:30:00Z, TRIP_VALIDATION_TOO_LATE"
    })
    void validate_OutsideTripWindow_RejectsWithoutWrites(String validationTime, String code) {
        Request request = request(insertTicket("SINGLE_JOURNEY"));
        when(clock.instant()).thenReturn(Instant.parse(validationTime));

        TicketingApiException rejection = assertThrows(TicketingApiException.class,
                () -> validation.validate(request, operator, UUID.randomUUID().toString(), JWT, TRACE));

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, rejection.status());
        assertEquals(code, rejection.code());
        assertEquals(1, storedTicket(request).getRemainingJourneys());
        assertEquals(0L, historyCount(request.ticketId()));
        assertEquals(0L, eventCount(occurrence));
    }

    @Test
    void validate_SameOccurrenceWithNewKey_RejectsWithoutAnotherJourney() {
        Request request = request(insertTicket("TEN_JOURNEYS"));
        validation.validate(request, operator, "first", JWT, TRACE);

        var failure = assertThrows(TicketingApiException.class,
                () -> validation.validate(request, operator, "second", JWT, TRACE));

        assertEquals("TICKET_ALREADY_USED_ON_OCCURRENCE", failure.code());
        assertEquals(9, storedTicket(request).getRemainingJourneys());
        assertEquals(1L, historyCount(request.ticketId()));
        assertEquals(1L, eventCount(occurrence));
    }

    @Test
    void validate_SameOperatorKeyWithChangedRequest_RejectsBeforeCallingCoreAgain() {
        Request request = request(insertTicket("TEN_JOURNEYS"));
        String key = UUID.randomUUID().toString();
        validation.validate(request, operator, key, JWT, TRACE);
        Request changed = new Request(request.ticketId(), request.plannedTripId(), DATE.plusDays(1));

        var failure = assertThrows(TicketingApiException.class,
                () -> validation.validate(changed, operator, key, JWT, TRACE));

        assertEquals("IDEMPOTENCY_KEY_REUSED", failure.code());
        assertEquals(1L, historyCount(request.ticketId()));
        verify(core, times(1)).resolve(any(UUID.class), any(LocalDate.class), eq(JWT), eq(TRACE));
    }

    @Test
    void validate_OutboxInsertFails_RollsBackTicketAndHistory() {
        Request request = request(insertTicket("SINGLE_JOURNEY"));
        String key = UUID.randomUUID().toString();
        jdbc.execute("""
                ALTER TABLE validation_event_outbox ADD CONSTRAINT test_stage_failure
                    CHECK (correlation_id IS DISTINCT FROM 'fail-outbox-insert')
                """);
        try {
            assertThrows(DataIntegrityViolationException.class,
                    () -> validation.validate(request, operator, key, JWT, "fail-outbox-insert"));

            Ticket ticket = storedTicket(request);
            assertEquals(TicketState.COMPRADO, ticket.getState());
            assertEquals(1, ticket.getRemainingJourneys());
            assertNull(ticket.getFirstValidatedAt());
            assertEquals(0L, historyCount(request.ticketId()));
            assertEquals(0L, eventCount(occurrence));
            assertTrue(history.findByOperatorIdAndIdempotencyKey(operator, key).isEmpty());
        } finally {
            jdbc.execute("ALTER TABLE validation_event_outbox DROP CONSTRAINT test_stage_failure");
        }

        Result accepted = validation.validate(request, operator, key, JWT, TRACE);

        assertFalse(accepted.replayed());
        assertEquals(TicketState.ESGOTADO, storedTicket(request).getState());
        assertEquals(1L, historyCount(request.ticketId()));
        assertEquals(1L, eventCount(occurrence));
    }

    @Test
    void validate_ConcurrentAttemptsForLastJourney_AcceptsOnlyOneOccurrence() throws Exception {
        UUID ticketId = insertTicket("SINGLE_JOURNEY");
        Request first = request(ticketId);
        Request second = request(ticketId);
        UUID otherOccurrence = UUID.randomUUID();
        synchronizeCore(first, second, otherOccurrence);

        List<String> results = runInParallel(first, "last-first", second, "last-second");

        assertTrue(results.contains("ACCEPTED"));
        assertTrue(results.contains("TICKET_EXHAUSTED"));
        assertEquals(0, storedTicket(first).getRemainingJourneys());
        assertEquals(1L, historyCount(ticketId));
        assertEquals(1L, eventCount(occurrence) + eventCount(otherOccurrence));
    }

    @Test
    void validate_ConcurrentSameKeyAcrossTickets_RollsBackLosingAttempt() throws Exception {
        Request first = request(insertTicket("SINGLE_JOURNEY"));
        Request second = request(insertTicket("SINGLE_JOURNEY"));
        UUID otherOccurrence = UUID.randomUUID();
        synchronizeCore(first, second, otherOccurrence);
        String key = UUID.randomUUID().toString();

        List<String> results = runInParallel(first, key, second, key);

        assertTrue(results.contains("ACCEPTED"));
        assertTrue(results.contains("IDEMPOTENCY_KEY_REUSED"));
        assertEquals(1, storedTicket(first).getRemainingJourneys() + storedTicket(second).getRemainingJourneys());
        assertEquals(1L, historyCount(first.ticketId()) + historyCount(second.ticketId()));
        assertEquals(1L, eventCount(occurrence) + eventCount(otherOccurrence));
    }

    @Test
    void validate_ConcurrentIdenticalRequests_ReturnsSameAcceptanceAndStagesOneEvent() throws Exception {
        Request request = request(insertTicket("TEN_JOURNEYS"));
        String key = UUID.randomUUID().toString();
        CyclicBarrier barrier = new CyclicBarrier(2);
        when(core.resolve(request.plannedTripId(), DATE, JWT, TRACE)).thenAnswer(call -> {
            barrier.await(10, TimeUnit.SECONDS);
            return scheduledOccurrence(occurrence, request.plannedTripId());
        });

        Result left;
        Result right;
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> validation.validate(request, operator, key, JWT, TRACE));
            var second = executor.submit(() -> validation.validate(request, operator, key, JWT, TRACE));
            left = first.get(20, TimeUnit.SECONDS);
            right = second.get(20, TimeUnit.SECONDS);
        }

        assertEquals(left.validationId(), right.validationId());
        assertEquals(left.validatedAt(), right.validatedAt());
        assertTrue(left.replayed() ^ right.replayed(), "One acceptance and one replay are expected");
        assertEquals(9, storedTicket(request).getRemainingJourneys());
        assertEquals(1L, historyCount(request.ticketId()));
        assertEquals(1L, eventCount(occurrence));
    }

    private void synchronizeCore(Request first, Request second, UUID otherOccurrence) {
        CyclicBarrier barrier = new CyclicBarrier(2);
        when(core.resolve(eq(first.plannedTripId()), eq(DATE), eq(JWT), eq(TRACE))).thenAnswer(call -> {
            barrier.await(10, TimeUnit.SECONDS);
            return scheduledOccurrence(occurrence, first.plannedTripId());
        });
        when(core.resolve(eq(second.plannedTripId()), eq(DATE), eq(JWT), eq(TRACE))).thenAnswer(call -> {
            barrier.await(10, TimeUnit.SECONDS);
            return scheduledOccurrence(otherOccurrence, second.plannedTripId());
        });
    }

    private List<String> runInParallel(Request first, String firstKey, Request second, String secondKey)
            throws Exception {
        try (var executor = Executors.newFixedThreadPool(2)) {
            var left = executor.submit(() -> validationOutcome(first, firstKey));
            var right = executor.submit(() -> validationOutcome(second, secondKey));
            return List.of(left.get(20, TimeUnit.SECONDS), right.get(20, TimeUnit.SECONDS));
        }
    }

    private String validationOutcome(Request request, String key) {
        try {
            return validation.validate(request, operator, key, JWT, TRACE).outcome();
        } catch (TicketingApiException exception) {
            return exception.code();
        }
    }

    private static Request request(UUID ticketId) {
        return new Request(ticketId, UUID.randomUUID(), DATE);
    }

    private static Occurrence scheduledOccurrence(UUID id, UUID plannedTripId) {
        return new Occurrence(id, plannedTripId, DATE, DEPARTURE, ARRIVAL);
    }

    private Ticket storedTicket(Request request) {
        return tickets.findById(request.ticketId()).orElseThrow();
    }

    private long historyCount(UUID ticketId) {
        return jdbc.queryForObject(
                "SELECT COUNT(*) FROM ticket_validations WHERE ticket_id = ?", Long.class, ticketId);
    }

    private long eventCount(UUID occurrenceId) {
        return jdbc.queryForObject(
                "SELECT COUNT(*) FROM validation_event_outbox WHERE occurrence_id = ?", Long.class, occurrenceId);
    }

    private UUID insertTicket(String code) {
        UUID passengerId = UUID.randomUUID();
        UUID purchaseId = jdbc.queryForObject("""
                INSERT INTO purchases (passenger_id, ticket_type_id, idempotency_key, request_fingerprint,
                                       status, amount_snapshot, currency_snapshot, payment_operation_id)
                SELECT ?, id, ?, ?, 'COMPLETED', price_amount, currency_code, ?
                FROM ticket_types WHERE code = ?
                RETURNING id
                """, UUID.class, passengerId, UUID.randomUUID().toString(),
                "a".repeat(64), UUID.randomUUID(), code);
        return jdbc.queryForObject("""
                INSERT INTO tickets (purchase_id, ticket_type_id, passenger_id, remaining_journeys)
                SELECT p.id, p.ticket_type_id, p.passenger_id, tt.journey_limit
                FROM purchases p JOIN ticket_types tt ON tt.id = p.ticket_type_id
                WHERE p.id = ?
                RETURNING tickets.id
                """, UUID.class, purchaseId);
    }
}
