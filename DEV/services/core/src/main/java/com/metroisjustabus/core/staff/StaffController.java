package com.metroisjustabus.core.staff;

import com.metroisjustabus.core.domain.DisruptionHistoryEventType;
import com.metroisjustabus.core.domain.User;
import com.metroisjustabus.core.dto.DisruptionHistoryEntryDto;
import com.metroisjustabus.core.service.DisruptionService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Protected staff operational workspace endpoints.
 * Traceability: RF-017, RF-056, AS-02, AS-27, RNF-009, TASK-RBAC-02.
 */
@RestController
@RequestMapping("/api/v1/staff")
public class StaffController {

    private static final int DEFAULT_HISTORY_LIMIT = 50;

    private static final List<String> OPERATIONAL_SECTIONS = List.of(
        "network-and-schedules",
        "disruptions",
        "trip-capacity",
        "ticket-catalogue",
        "validation-activity",
        "activity-history"
    );

    private final DisruptionService disruptionService;

    public StaffController(DisruptionService disruptionService) {
        this.disruptionService = disruptionService;
    }

    /**
     * Returns the authenticated staff operator summary and available operational sections.
     *
     * @param user the authenticated staff principal
     * @return 200 OK with StaffOverviewDto
     */
    @GetMapping("/overview")
    @PreAuthorize("hasRole('STAFF')")
    public ResponseEntity<StaffOverviewDto> getOverview(@AuthenticationPrincipal User user) {
        requireVerifiedStaff(user);
        StaffOverviewDto overview = new StaffOverviewDto(
            user.getId(),
            user.getName(),
            user.getEmail(),
            user.getRole(),
            OPERATIONAL_SECTIONS
        );
        return ResponseEntity.ok(overview);
    }

    /**
     * Returns immutable disruption revision history across disruptions for staff review (RF-056).
     *
     * @param user the authenticated staff principal
     * @param disruptionId optional filter for a specific disruption UUID
     * @param eventType optional filter for revision event type (CREATED, UPDATED, RESOLVED, BASELINE)
     * @param from optional inclusive lower bound on changedAt (ISO-8601 instant)
     * @param to optional inclusive upper bound on changedAt (ISO-8601 instant)
     * @param limit maximum number of entries to return (1..200, default 50)
     * @return 200 OK with ordered disruption history entries (most recent first)
     */
    @GetMapping("/history/disruptions")
    @PreAuthorize("hasRole('STAFF')")
    public ResponseEntity<List<DisruptionHistoryEntryDto>> getDisruptionHistory(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) UUID disruptionId,
            @RequestParam(required = false) DisruptionHistoryEventType eventType,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(defaultValue = "" + DEFAULT_HISTORY_LIMIT) int limit) {
        requireVerifiedStaff(user);
        List<DisruptionHistoryEntryDto> entries = disruptionService.queryDisruptionHistory(
                disruptionId, eventType, from, to, limit);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(entries);
    }

    private static void requireVerifiedStaff(User user) {
        if (user == null || !"staff".equalsIgnoreCase(user.getRole())) {
            throw new AccessDeniedException("Verified staff principal is required");
        }
    }
}
