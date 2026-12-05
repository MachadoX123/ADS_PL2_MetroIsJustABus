package com.metroisjustabus.core.controller;

import com.metroisjustabus.core.domain.DayOfWeek;
import com.metroisjustabus.core.domain.OperationalCondition;
import com.metroisjustabus.core.dto.ScheduleDto;
import com.metroisjustabus.core.dto.UpdateScheduleRequestDto;
import com.metroisjustabus.core.service.ScheduleService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * REST controller exposing schedule consultation endpoints.
 * Aligned with design.md REST API endpoints structure.
 * 
 * Traceability:
 * - RF-004, RF-006: Consult schedules and planned trips
 * - RF-005: Schedules can vary by day of week and operational conditions
 * - RF-012: Unauthenticated access to network information
 */
@RestController
@RequestMapping("/api/v1/lines/{lineId}/schedules")
public class ScheduleController {

    private final ScheduleService scheduleService;

    public ScheduleController(ScheduleService scheduleService) {
        this.scheduleService = scheduleService;
    }

    /**
     * Retrieves all schedules for a specific line (summary view).
     * 
     * @param lineId the line ID
     * @return 200 OK with list of schedule summaries
     */
    @GetMapping
    public ResponseEntity<List<ScheduleDto>> getSchedulesByLineId(@PathVariable UUID lineId) {
        List<ScheduleDto> schedules = scheduleService.getSchedulesByLineId(lineId);
        return ResponseEntity.ok(schedules);
    }

    /**
     * Retrieves all schedules for a specific line with full details.
     * 
     * @param lineId the line ID
     * @return 200 OK with list of schedules with full details
     */
    @GetMapping("/full")
    public ResponseEntity<List<ScheduleDto>> getSchedulesByLineIdWithDetails(@PathVariable UUID lineId) {
        List<ScheduleDto> schedules = scheduleService.getSchedulesByLineIdWithDetails(lineId);
        return ResponseEntity.ok(schedules);
    }

    /**
     * Retrieves a specific schedule by ID.
     * 
     * @param lineId the line ID (for validation)
     * @param scheduleId the schedule ID
     * @return 200 OK with schedule details, or 404 if not found
     */
    @GetMapping("/{scheduleId}")
    public ResponseEntity<ScheduleDto> getScheduleById(
            @PathVariable UUID lineId, @PathVariable UUID scheduleId) {
        ScheduleDto schedule = scheduleService.getScheduleById(scheduleId);
        // Verify the schedule belongs to the specified line
        if (!schedule.lineId().equals(lineId)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(schedule);
    }

    /**
     * Retrieves schedules by line, day of week, and operational condition.
     * Supports RF-005: schedule variation by day and conditions.
     * 
     * @param lineId the line ID
     * @param dayOfWeek the day of week
     * @param operationalCondition the operational condition
     * @return 200 OK with list of matching schedules
     */
    @GetMapping("/by-condition")
    public ResponseEntity<List<ScheduleDto>> getSchedulesByCondition(
            @PathVariable UUID lineId,
            @RequestParam DayOfWeek dayOfWeek,
            @RequestParam(required = false, defaultValue = "NORMAL") OperationalCondition operationalCondition) {
        List<ScheduleDto> schedules = scheduleService.getSchedulesByLineIdAndDayAndCondition(
                lineId, dayOfWeek, operationalCondition);
        return ResponseEntity.ok(schedules);
    }

    /**
     * Updates a schedule. Staff only. Emits a ScheduleChanged event so that
     * subscribed passengers are notified (RF-043).
     *
     * @param lineId the line ID (for validation)
     * @param scheduleId the schedule ID
     * @param dto the fields to update
     * @return 200 OK with the updated schedule, or 404 if not found
     */
    @PatchMapping("/{scheduleId}")
    @PreAuthorize("hasRole('STAFF')")
    public ResponseEntity<ScheduleDto> updateSchedule(
            @PathVariable UUID lineId,
            @PathVariable UUID scheduleId,
            @Valid @RequestBody UpdateScheduleRequestDto dto) {
        ScheduleDto updated = scheduleService.updateSchedule(scheduleId, dto);
        if (!updated.lineId().equals(lineId)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(updated);
    }
}
