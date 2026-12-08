package com.metroisjustabus.ticketing.catalogue.api;

import com.metroisjustabus.ticketing.catalogue.TicketCatalogueService;
import com.metroisjustabus.ticketing.catalogue.api.dto.StaffTicketTypeResponse;
import com.metroisjustabus.ticketing.catalogue.api.dto.UpdateTicketTypeRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/ticketing/staff/ticket-types")
public class StaffTicketCatalogueController {
    private final TicketCatalogueService catalogue;

    public StaffTicketCatalogueController(TicketCatalogueService catalogue) {
        this.catalogue = catalogue;
    }

    @GetMapping
    public ResponseEntity<List<StaffTicketTypeResponse>> ticketTypes() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(catalogue.listManagedTicketTypes());
    }

    @PatchMapping("/{id}")
    public ResponseEntity<StaffTicketTypeResponse> updateTicketType(
            @PathVariable UUID id, @Valid @RequestBody UpdateTicketTypeRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(catalogue.updateTicketType(id, request));
    }
}
