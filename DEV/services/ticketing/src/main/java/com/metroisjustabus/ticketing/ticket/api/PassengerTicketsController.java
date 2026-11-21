package com.metroisjustabus.ticketing.ticket.api;

import com.metroisjustabus.ticketing.security.TicketingPrincipal;
import com.metroisjustabus.ticketing.ticket.PassengerTicketQueryService;
import com.metroisjustabus.ticketing.ticket.api.dto.TicketSummaryResponse;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** TASK-TKP-13: My Tickets. Owner comes only from Core-verified authentication. */
@RestController
@RequestMapping("/api/v1/ticketing/tickets")
public class PassengerTicketsController {

    private final PassengerTicketQueryService query;

    public PassengerTicketsController(PassengerTicketQueryService query) {
        this.query = query;
    }

    @GetMapping
    public ResponseEntity<List<TicketSummaryResponse>> listMyTickets(
            @AuthenticationPrincipal TicketingPrincipal passenger) {
        // The security filter rejects unauthenticated / non-passenger callers.
        // Guard this boundary too if the principal is ever wired incorrectly.
        if (passenger == null || !"passenger".equals(passenger.role())) {
            throw new IllegalStateException("Verified passenger identity is required");
        }
        return ResponseEntity.ok().header("Cache-Control", "no-store")
                .body(query.listForPassenger(passenger.userId()));
    }
}
