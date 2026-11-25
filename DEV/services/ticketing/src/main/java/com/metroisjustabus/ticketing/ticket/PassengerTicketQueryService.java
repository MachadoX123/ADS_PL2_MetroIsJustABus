package com.metroisjustabus.ticketing.ticket;

import com.metroisjustabus.ticketing.ticket.api.dto.TicketSummaryResponse;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read-only ownership-scoped query; never accepts an owner from an HTTP parameter. */
@Service
public class PassengerTicketQueryService {

    private final TicketRepository tickets;

    public PassengerTicketQueryService(TicketRepository tickets) {
        this.tickets = tickets;
    }

    @Transactional(readOnly = true)
    public List<TicketSummaryResponse> listForPassenger(UUID verifiedPassengerId) {
        Objects.requireNonNull(verifiedPassengerId, "verified passenger ID is required");
        return tickets.findByPassengerIdOrderByCreatedAtDesc(verifiedPassengerId).stream()
                .map(TicketSummaryResponse::from)
                .toList();
    }
}
