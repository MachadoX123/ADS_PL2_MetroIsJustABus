package com.metroisjustabus.ticketing.ticket;

import com.metroisjustabus.ticketing.api.TicketingApiException;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Component;

/** Checks ticket eligibility and updates an accepted ticket at the caller's validation instant. */
@Component
public class TicketValidationRules {

    private static final String DAILY_PASS = "DAILY_24H";
    private static final String MONTHLY_PASS = "MONTHLY_PASS";
    private static final String FIRST_VALIDATION = "FIRST_ACCEPTED_VALIDATION";
    private static final Duration DAILY_PASS_VALIDITY = Duration.ofHours(24);
    // Provisional fixed duration, pending team confirmation (RV-02).
    private static final Duration MONTHLY_PASS_VALIDITY = Duration.ofDays(30);

    public void apply(Ticket ticket, Instant validatedAt) {
        rejectTerminalState(ticket.getState());

        Instant expiry = ticket.effectiveExpiry();
        if (expiry != null && !validatedAt.isBefore(expiry)) {
            throw expired();
        }

        Integer remaining = ticket.getRemainingJourneys();
        if (remaining != null) {
            if (remaining <= 0) {
                throw exhausted();
            }
            ticket.consumeJourney(validatedAt);
            return;
        }

        if (ticket.getFirstValidatedAt() != null) {
            if (expiry == null) {
                throw unavailablePolicy();
            }
            return;
        }

        String validityPolicy = ticket.getValidityPolicySnapshot();
        if (!FIRST_VALIDATION.equals(validityPolicy)) {
            throw unavailablePolicy();
        }
        String typeCode = ticket.getTicketTypeCodeSnapshot();
        if (typeCode == null) {
            throw unavailablePolicy();
        }
        Duration validity = switch (typeCode) {
            case DAILY_PASS -> DAILY_PASS_VALIDITY;
            case MONTHLY_PASS -> MONTHLY_PASS_VALIDITY;
            default -> throw unavailablePolicy();
        };
        ticket.activatePass(validatedAt, validatedAt.plus(validity));
    }

    private static void rejectTerminalState(TicketState state) {
        switch (state) {
            case CANCELADO ->
                throw TicketingApiException.businessRule("TICKET_CANCELLED", "Ticket is cancelled");
            case ESGOTADO -> throw exhausted();
            case EXPIRADO -> throw expired();
            case COMPRADO, ATIVO -> { }
        }
    }

    private static TicketingApiException expired() {
        return TicketingApiException.businessRule("TICKET_EXPIRED", "Ticket has expired");
    }

    private static TicketingApiException exhausted() {
        return TicketingApiException.businessRule("TICKET_EXHAUSTED", "Ticket has no journeys remaining");
    }

    private static TicketingApiException unavailablePolicy() {
        return TicketingApiException.unavailable(
                "VALIDITY_POLICY_NOT_CONFIGURED", "Ticket validity could not be determined");
    }
}
