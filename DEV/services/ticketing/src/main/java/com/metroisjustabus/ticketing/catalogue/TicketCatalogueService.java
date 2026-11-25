package com.metroisjustabus.ticketing.catalogue;

import com.metroisjustabus.ticketing.catalogue.api.dto.TicketTypeResponse;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read-only access to the staff-configured ticket catalogue (REQ-TKP-01). */
@Service
public class TicketCatalogueService {

    private final TicketTypeRepository ticketTypes;

    public TicketCatalogueService(TicketTypeRepository ticketTypes) {
        this.ticketTypes = ticketTypes;
    }

    @Transactional(readOnly = true)
    public List<TicketTypeResponse> listAvailableTicketTypes() {
        return ticketTypes.findByAvailableTrueOrderByCodeAsc().stream()
                .map(TicketTypeResponse::from)
                .toList();
    }
}
