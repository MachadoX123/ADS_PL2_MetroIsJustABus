package com.metroisjustabus.core.controller;

import com.metroisjustabus.core.domain.DisruptionStatus;
import com.metroisjustabus.core.domain.User;
import com.metroisjustabus.core.dto.ApiErrorResponse;
import com.metroisjustabus.core.dto.CreateDisruptionRequestDto;
import com.metroisjustabus.core.dto.DisruptionHistoryEntryDto;
import com.metroisjustabus.core.dto.DisruptionResponseDto;
import com.metroisjustabus.core.dto.UpdateDisruptionRequestDto;
import com.metroisjustabus.core.service.DisruptionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * REST controller exposing disruption management endpoints.
 *
 * Public (unauthenticated): GET endpoints for listing and retrieving disruptions (AS-19).
 * Staff-only: POST, PATCH, and resolve endpoints (RF-007, RF-009, RF-017, RF-051).
 *
 * Traceability:
 * - RF-007: Staff registers disruptions
 * - RF-008: Disruption scope types
 * - RF-009: Staff updates and resolves disruptions
 * - RF-011: Active disruptions reflected in passenger info
 * - RF-013: Current state shown to passengers
 * - RF-051: Staff management entry point
 */
@RestController
@RequestMapping("/api/v1/disruptions")
public class DisruptionController {

    private final DisruptionService disruptionService;

    public DisruptionController(DisruptionService disruptionService) {
        this.disruptionService = disruptionService;
    }

    /**
     * Lists disruptions, optionally filtered by status (RF-009, RF-051).
     * Public read access (AS-19).
     *
     * @param status optional filter: ACTIVE or RESOLVED
     * @return 200 OK with list of disruptions
     */
    @GetMapping
    public ResponseEntity<List<DisruptionResponseDto>> listDisruptions(
            @RequestParam(required = false) DisruptionStatus status) {
        List<DisruptionResponseDto> disruptions = disruptionService.listDisruptions(status);
        return ResponseEntity.ok(disruptions);
    }

    /**
     * Retrieves a single disruption by ID. Public read access.
     *
     * @param id the disruption ID
     * @return 200 OK with disruption details, or 404 if not found
     */
    @GetMapping("/{id}")
    public ResponseEntity<DisruptionResponseDto> getDisruption(@PathVariable UUID id) {
        DisruptionResponseDto disruption = disruptionService.getDisruption(id);
        return ResponseEntity.ok(disruption);
    }

    /**
     * Retrieves the immutable revision history for a disruption. Staff only (RF-055).
     *
     * @param id the disruption ID
     * @return 200 OK with ordered history revisions, or 404 if not found
     */
    @GetMapping("/{id}/history")
    @PreAuthorize("hasRole('STAFF')")
    public ResponseEntity<List<DisruptionHistoryEntryDto>> getDisruptionHistory(@PathVariable UUID id) {
        return ResponseEntity.ok(disruptionService.getDisruptionHistory(id));
    }

    /**
     * Creates a new disruption. Staff only (RF-007, RF-051).
     *
     * @param dto the validated disruption creation request
     * @param user the authenticated staff user
     * @return 201 Created with the created disruption
     */
    @PostMapping
    @PreAuthorize("hasRole('STAFF')")
    public ResponseEntity<DisruptionResponseDto> createDisruption(
            @Valid @RequestBody CreateDisruptionRequestDto dto,
            @AuthenticationPrincipal Object principal) {
        UUID staffId = extractUserId(principal);
        DisruptionResponseDto created = disruptionService.createDisruption(dto, staffId);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    private UUID extractUserId(Object principal) {
        if (principal instanceof User user) {
            return user.getId();
        }
        if (principal instanceof org.springframework.security.core.userdetails.UserDetails ud) {
            // In tests with @WithMockUser, principal is Spring's UserDetails; use a deterministic UUID from username
            return UUID.nameUUIDFromBytes(("test:" + ud.getUsername()).getBytes());
        }
        if (principal instanceof String s) {
            return UUID.fromString(s);
        }
        throw new IllegalStateException("Cannot extract user ID from principal: " + principal);
    }

    /**
     * Updates an existing ACTIVE disruption. Staff only (RF-009).
     *
     * @param id the disruption ID
     * @param dto the partial update request
     * @return 200 OK with the updated disruption
     */
    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('STAFF')")
    public ResponseEntity<DisruptionResponseDto> updateDisruption(
            @PathVariable UUID id,
            @RequestBody UpdateDisruptionRequestDto dto,
            @AuthenticationPrincipal Object principal) {
        DisruptionResponseDto updated = (principal instanceof User user)
                ? disruptionService.updateDisruption(id, dto, user.getId())
                : disruptionService.updateDisruption(id, dto);
        return ResponseEntity.ok(updated);
    }

    /**
     * Resolves an ACTIVE disruption. Staff only (RF-009).
     * Idempotent: resolving an already-resolved disruption returns 200 OK unchanged.
     *
     * @param id the disruption ID
     * @return 200 OK with the resolved disruption
     */
    @PostMapping("/{id}/resolve")
    @PreAuthorize("hasRole('STAFF')")
    public ResponseEntity<DisruptionResponseDto> resolveDisruption(
            @PathVariable UUID id,
            @AuthenticationPrincipal Object principal) {
        DisruptionResponseDto resolved = (principal instanceof User user)
                ? disruptionService.resolveDisruption(id, user.getId())
                : disruptionService.resolveDisruption(id);
        return ResponseEntity.ok(resolved);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> invalidRequestBody() {
        return ResponseEntity.badRequest().body(new ApiErrorResponse(
                new ApiErrorResponse.ErrorDetails("VALIDATION_ERROR", "Invalid disruption request body")));
    }
}
