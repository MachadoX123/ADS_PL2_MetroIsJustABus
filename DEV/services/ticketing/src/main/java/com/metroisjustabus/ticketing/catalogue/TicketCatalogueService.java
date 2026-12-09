package com.metroisjustabus.ticketing.catalogue;

import com.metroisjustabus.ticketing.api.TicketingApiException;
import com.metroisjustabus.ticketing.catalogue.api.dto.StaffTicketTypeResponse;
import com.metroisjustabus.ticketing.catalogue.api.dto.TicketTypeResponse;
import com.metroisjustabus.ticketing.catalogue.api.dto.UpdateTicketTypeRequest;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Public browsing and staff management of the configured ticket catalogue. */
@Service
public class TicketCatalogueService {

    private static final Set<String> MANAGED_CODES = Set.of(
            "SINGLE_JOURNEY", "TEN_JOURNEYS", "DAILY_24H", "MONTHLY_PASS");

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

    @Transactional(readOnly = true)
    public List<StaffTicketTypeResponse> listManagedTicketTypes() {
        return ticketTypes.findByCodeInOrderByCodeAsc(MANAGED_CODES).stream()
                .map(StaffTicketTypeResponse::from)
                .toList();
    }

    @Transactional
    public StaffTicketTypeResponse updateTicketType(UUID id, UpdateTicketTypeRequest request) {
        TicketType type = ticketTypes.findManagedForUpdate(id, MANAGED_CODES)
                .orElseThrow(() -> TicketingApiException.notFound("TICKET_TYPE_NOT_FOUND",
                        "Ticket type does not exist in the manageable catalogue"));
        if (Boolean.TRUE.equals(request.available()) && request.price() == null
                && type.getPriceAmount().signum() <= 0) {
            throw TicketingApiException.validation("Set a positive price before making the ticket type available");
        }
        type.editCatalogueFields(request.name(), request.price(), request.available());
        return StaffTicketTypeResponse.from(type);
    }
}
