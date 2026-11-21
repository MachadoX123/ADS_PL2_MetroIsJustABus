package com.metroisjustabus.core.controller;

import com.metroisjustabus.core.dto.LineDto;
import com.metroisjustabus.core.service.LineService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * REST controller exposing line consultation endpoints.
 * Aligned with design.md REST API endpoints structure.
 * 
 * Traceability:
 * - RF-001: Consult all bus lines
 * - RF-001, RF-003: Consult specific line details with ordered sequence of stops
 * - RF-012: Unauthenticated access to network information
 */
@RestController
@RequestMapping("/api/v1/lines")
public class LineController {

    private final LineService lineService;

    public LineController(LineService lineService) {
        this.lineService = lineService;
    }

    /**
     * Retrieves all bus lines (summary view).
     * 
     * @return 200 OK with list of line summaries
     */
    @GetMapping
    public ResponseEntity<List<LineDto>> getAllLines() {
        List<LineDto> lines = lineService.getAllLines();
        return ResponseEntity.ok(lines);
    }

    /**
     * Retrieves all bus lines with full details including stops.
     * 
     * @return 200 OK with list of lines with full details
     */
    @GetMapping("/full")
    public ResponseEntity<List<LineDto>> getAllLinesWithDetails() {
        List<LineDto> lines = lineService.getAllLinesWithDetails();
        return ResponseEntity.ok(lines);
    }

    /**
     * Retrieves a specific line by ID with full details including stops.
     * 
     * @param id the line ID
     * @return 200 OK with line details, or 404 if not found
     */
    @GetMapping("/{id}")
    public ResponseEntity<LineDto> getLineById(@PathVariable UUID id) {
        LineDto line = lineService.getLineById(id);
        return ResponseEntity.ok(line);
    }

    /**
     * Retrieves a specific line by ID (summary view).
     * 
     * @param id the line ID
     * @return 200 OK with line summary, or 404 if not found
     */
    @GetMapping("/{id}/summary")
    public ResponseEntity<LineDto> getLineByIdSummary(@PathVariable UUID id) {
        LineDto line = lineService.getLineByIdSummary(id);
        return ResponseEntity.ok(line);
    }

    /**
     * Searches lines by name (case-insensitive partial match).
     * 
     * @param name the search query
     * @return 200 OK with list of matching lines
     */
    @GetMapping("/search")
    public ResponseEntity<List<LineDto>> searchLinesByName(@RequestParam String name) {
        List<LineDto> lines = lineService.searchLinesByName(name);
        return ResponseEntity.ok(lines);
    }
}
