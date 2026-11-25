package com.metroisjustabus.ticketing.catalogue.api;

import com.metroisjustabus.ticketing.catalogue.TicketCatalogueService;
import com.metroisjustabus.ticketing.catalogue.api.dto.TicketTypeResponse;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Catalogue browsing only; staff-facing catalogue mutations are a separate feature. */
@RestController
@RequestMapping("/api/v1/ticketing")
public class TicketCatalogueController {

    private final TicketCatalogueService catalogue;

    public TicketCatalogueController(TicketCatalogueService catalogue) {
        this.catalogue = catalogue;
    }

    @GetMapping("/ticket-types")
    public ResponseEntity<List<TicketTypeResponse>> availableTicketTypes() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(catalogue.listAvailableTicketTypes());
    }
}
