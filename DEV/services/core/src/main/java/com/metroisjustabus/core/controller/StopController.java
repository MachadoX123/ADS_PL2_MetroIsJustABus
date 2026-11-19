package com.metroisjustabus.core.controller;

import com.metroisjustabus.core.dto.StopDto;
import com.metroisjustabus.core.service.StopService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * REST controller exposing stop consultation endpoints.
 * Aligned with design.md REST API endpoints structure.
 * 
 * Traceability:
 * - RF-002: Consult all stops
 * - RF-002: Consult specific stop details with serving lines
 * - RF-012: Unauthenticated access to network information
 */
@RestController
@RequestMapping("/api/v1/stops")
public class StopController {

    private final StopService stopService;

    public StopController(StopService stopService) {
        this.stopService = stopService;
    }

    /**
     * Retrieves all stops (summary view).
     * 
     * @return 200 OK with list of stop summaries
     */
    @GetMapping
    public ResponseEntity<List<StopDto>> getAllStops() {
        List<StopDto> stops = stopService.getAllStops();
        return ResponseEntity.ok(stops);
    }

    /**
     * Retrieves all stops with full details including serving lines.
     * 
     * @return 200 OK with list of stops with full details
     */
    @GetMapping("/full")
    public ResponseEntity<List<StopDto>> getAllStopsWithDetails() {
        List<StopDto> stops = stopService.getAllStopsWithDetails();
        return ResponseEntity.ok(stops);
    }

    /**
     * Retrieves a specific stop by ID with full details.
     * 
     * @param id the stop ID
     * @return 200 OK with stop details, or 404 if not found
     */
    @GetMapping("/{id}")
    public ResponseEntity<StopDto> getStopById(@PathVariable UUID id) {
        StopDto stop = stopService.getStopById(id);
        return ResponseEntity.ok(stop);
    }

    /**
     * Retrieves stops served by a specific line, in sequence order.
     * 
     * @param lineId the line ID
     * @return 200 OK with list of stops for the line
     */
    @GetMapping("/by-line/{lineId}")
    public ResponseEntity<List<StopDto>> getStopsByLineId(@PathVariable UUID lineId) {
        List<StopDto> stops = stopService.getStopsByLineId(lineId);
        return ResponseEntity.ok(stops);
    }

    /**
     * Retrieves line IDs that serve a specific stop.
     * 
     * @param stopId the stop ID
     * @return 200 OK with list of line IDs
     */
    @GetMapping("/{stopId}/lines")
    public ResponseEntity<List<UUID>> getLineIdsByStopId(@PathVariable UUID stopId) {
        List<UUID> lineIds = stopService.getLineIdsByStopId(stopId);
        return ResponseEntity.ok(lineIds);
    }

    /**
     * Searches stops by name (case-insensitive partial match).
     * 
     * @param name the search query
     * @return 200 OK with list of matching stops
     */
    @GetMapping("/search")
    public ResponseEntity<List<StopDto>> searchStopsByName(@RequestParam String name) {
        List<StopDto> stops = stopService.searchStopsByName(name);
        return ResponseEntity.ok(stops);
    }
}
