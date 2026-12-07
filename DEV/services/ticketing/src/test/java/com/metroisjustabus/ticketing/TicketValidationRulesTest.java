package com.metroisjustabus.ticketing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.metroisjustabus.ticketing.api.TicketingApiException;
import com.metroisjustabus.ticketing.catalogue.TicketType;
import com.metroisjustabus.ticketing.ticket.Ticket;
import com.metroisjustabus.ticketing.ticket.TicketState;
import com.metroisjustabus.ticketing.ticket.TicketValidationRules;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

class TicketValidationRulesTest {

    private static final Instant FIRST_USE = Instant.parse("2026-11-28T15:00:00Z");
    private static final Instant ISSUED_AT = FIRST_USE.minus(1, ChronoUnit.DAYS);
    private static final Instant DAILY_EXPIRY = FIRST_USE.plus(24, ChronoUnit.HOURS);
    private static final String FIRST_VALIDATION = "FIRST_ACCEPTED_VALIDATION";

    private final TicketValidationRules rules = new TicketValidationRules();

    @Test
    void apply_SingleJourney_ConsumesJourneyAndExhaustsTicket() {
        Ticket ticket = ticket("SINGLE_JOURNEY", 1, "PER_JOURNEY");

        rules.apply(ticket, FIRST_USE);

        assertEquals(0, ticket.getRemainingJourneys());
        assertEquals(TicketState.ESGOTADO, ticket.getState());
        assertEquals(FIRST_USE, ticket.getFirstValidatedAt());
    }

    @Test
    void apply_TenJourneyTicket_ConsumesOnePerUseAndKeepsFirstUse() {
        Ticket ticket = ticket("TEN_JOURNEYS", 10, "PER_JOURNEY");

        rules.apply(ticket, FIRST_USE);

        assertEquals(9, ticket.getRemainingJourneys());
        assertEquals(TicketState.ATIVO, ticket.getState());

        rules.apply(ticket, FIRST_USE.plus(1, ChronoUnit.HOURS));

        assertEquals(8, ticket.getRemainingJourneys());
        assertEquals(FIRST_USE, ticket.getFirstValidatedAt());
    }

    @Test
    void apply_LegacyJourneyTicket_UsesItsIssuedJourneyBalance() {
        Ticket ticket = ticket("DEMO_SINGLE_1", 1, FIRST_VALIDATION);

        rules.apply(ticket, FIRST_USE);

        assertEquals(0, ticket.getRemainingJourneys());
        assertEquals(TicketState.ESGOTADO, ticket.getState());
    }

    @Test
    void apply_DailyPass_ActivatesFor24HoursAndKeepsOriginalWindow() {
        Ticket pass = ticket("DAILY_24H", null, FIRST_VALIDATION);

        rules.apply(pass, FIRST_USE);

        assertEquals(TicketState.ATIVO, pass.getState());
        assertEquals(FIRST_USE, pass.getFirstValidatedAt());
        assertEquals(DAILY_EXPIRY, pass.getExpiresAt());
        assertNull(pass.getRemainingJourneys());

        rules.apply(pass, DAILY_EXPIRY.minusNanos(1));

        assertEquals(FIRST_USE, pass.getFirstValidatedAt());
        assertEquals(DAILY_EXPIRY, pass.getExpiresAt());
    }

    @Test
    void apply_DailyPassAtExpiry_RejectsWithoutChangingWindow() {
        Ticket pass = ticket("DAILY_24H", null, FIRST_VALIDATION);
        rules.apply(pass, FIRST_USE);

        assertRejected(pass, DAILY_EXPIRY, "TICKET_EXPIRED");

        assertEquals(FIRST_USE, pass.getFirstValidatedAt());
        assertEquals(DAILY_EXPIRY, pass.getExpiresAt());
    }

    @Test
    void apply_JourneyTicketWithStoredExpiry_RejectsAtDeadlineWithoutConsumption() {
        Ticket ticket = ticket("TEN_JOURNEYS", 10, "PER_JOURNEY");
        ReflectionTestUtils.setField(ticket, "expiresAt", FIRST_USE);

        assertRejected(ticket, FIRST_USE, "TICKET_EXPIRED");

        assertEquals(10, ticket.getRemainingJourneys());
        assertNull(ticket.getFirstValidatedAt());
    }

    @ParameterizedTest
    @CsvSource({
        "CANCELADO, TICKET_CANCELLED",
        "EXPIRADO, TICKET_EXPIRED",
        "ESGOTADO, TICKET_EXHAUSTED"
    })
    void apply_TerminalState_RejectsWithReasonAndPreservesTicket(TicketState state, String code) {
        Ticket ticket = ticket("SINGLE_JOURNEY", 1, "PER_JOURNEY");
        ReflectionTestUtils.setField(ticket, "state", state);

        assertRejected(ticket, FIRST_USE, code);

        assertEquals(state, ticket.getState());
        assertEquals(1, ticket.getRemainingJourneys());
        assertNull(ticket.getFirstValidatedAt());
    }

    @Test
    void apply_ZeroBalance_RejectsWithoutConsumingAnotherJourney() {
        Ticket ticket = ticket("TEN_JOURNEYS", 0, "PER_JOURNEY");

        assertRejected(ticket, FIRST_USE, "TICKET_EXHAUSTED");

        assertEquals(0, ticket.getRemainingJourneys());
        assertNull(ticket.getFirstValidatedAt());
    }

    @Test
    void apply_MonthlyPassWithWindow_UsesStoredDates() {
        Ticket pass = ticket("MONTHLY_PASS", null, FIRST_VALIDATION);
        Instant storedExpiry = FIRST_USE.plus(31, ChronoUnit.DAYS);
        ReflectionTestUtils.setField(pass, "state", TicketState.ATIVO);
        ReflectionTestUtils.setField(pass, "firstValidatedAt", FIRST_USE);
        ReflectionTestUtils.setField(pass, "expiresAt", storedExpiry);

        rules.apply(pass, FIRST_USE.plus(1, ChronoUnit.HOURS));

        assertEquals(FIRST_USE, pass.getFirstValidatedAt());
        assertEquals(storedExpiry, pass.getExpiresAt());
    }

    @Test
    void apply_UnactivatedMonthlyPass_ActivatesFor30DaysAndPreservesWindow() {
        Ticket pass = ticket("MONTHLY_PASS", null, FIRST_VALIDATION);
        Instant expiry = FIRST_USE.plus(30, ChronoUnit.DAYS);

        rules.apply(pass, FIRST_USE);
        assertEquals(TicketState.ATIVO, pass.getState());
        assertEquals(FIRST_USE, pass.getFirstValidatedAt());
        assertEquals(expiry, pass.getExpiresAt());
        assertNull(pass.getRemainingJourneys());

        rules.apply(pass, expiry.minusNanos(1));
        assertRejected(pass, expiry, "TICKET_EXPIRED");
        assertEquals(FIRST_USE, pass.getFirstValidatedAt());
        assertEquals(expiry, pass.getExpiresAt());
    }

    @Test
    void apply_UnknownPass_StillRequiresConfiguredValidityPolicy() {
        Ticket pass = ticket("UNKNOWN_PASS", null, FIRST_VALIDATION);

        var error = assertThrows(TicketingApiException.class, () -> rules.apply(pass, FIRST_USE));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.status());
        assertEquals("VALIDITY_POLICY_NOT_CONFIGURED", error.code());
        assertEquals(TicketState.COMPRADO, pass.getState());
        assertNull(pass.getFirstValidatedAt());
        assertNull(pass.getExpiresAt());
    }

    @ParameterizedTest
    @CsvSource({"SINGLE_JOURNEY, 1", "TEN_JOURNEYS, 10"})
    void apply_JourneyWithoutStoredExpiry_RejectsAtIssuanceDeadline(String code, int journeys) {
        Ticket ticket = ticket(code, journeys, "PER_JOURNEY");
        Instant expiry = ISSUED_AT.plus(365, ChronoUnit.DAYS);

        assertEquals(expiry, ticket.effectiveExpiry());
        assertEquals(TicketState.COMPRADO, ticket.effectiveState(expiry.minusNanos(1)));
        assertEquals(TicketState.EXPIRADO, ticket.effectiveState(expiry));
        assertRejected(ticket, expiry, "TICKET_EXPIRED");
        assertEquals(journeys, ticket.getRemainingJourneys());
        assertEquals(TicketState.COMPRADO, ticket.getState());
        assertNull(ticket.getFirstValidatedAt());
        assertNull(ticket.getExpiresAt());

        rules.apply(ticket, expiry.minusNanos(1));
        assertEquals(journeys - 1, ticket.getRemainingJourneys());
        assertEquals(expiry, ticket.effectiveExpiry());
    }

    private void assertRejected(Ticket ticket, Instant at, String code) {
        var error = assertThrows(TicketingApiException.class, () -> rules.apply(ticket, at));
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, error.status());
        assertEquals(code, error.code());
    }

    private static Ticket ticket(String code, Integer journeys, String policy) {
        TicketType type = new TicketType(code, code, BigDecimal.ONE, "EUR", journeys, policy, true);
        Ticket ticket = new Ticket(null, type, UUID.randomUUID(), journeys);
        ReflectionTestUtils.setField(ticket, "createdAt", ISSUED_AT);
        return ticket;
    }
}
