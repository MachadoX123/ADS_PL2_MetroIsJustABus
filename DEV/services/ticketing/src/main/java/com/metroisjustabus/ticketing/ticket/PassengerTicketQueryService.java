package com.metroisjustabus.ticketing.ticket;

import com.metroisjustabus.ticketing.ticket.api.dto.TicketSummaryResponse;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read-only ownership-scoped query; never accepts an owner from an HTTP parameter. */
@Service
public class PassengerTicketQueryService {

    private final TicketRepository tickets;
    private final Clock clock;

    public PassengerTicketQueryService(TicketRepository tickets, @Qualifier("ticketValidationClock") Clock clock) {
        this.tickets = tickets;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<TicketSummaryResponse> listForPassenger(UUID verifiedPassengerId) {
        Objects.requireNonNull(verifiedPassengerId, "verified passenger ID is required");
        Instant now = clock.instant();
        return tickets.findByPassengerIdOrderByCreatedAtDesc(verifiedPassengerId).stream()
                .map(ticket -> TicketSummaryResponse.from(ticket, now))
                .toList();
    }
}
