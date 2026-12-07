package com.metroisjustabus.core.staff;

import com.metroisjustabus.core.domain.User;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Protected staff operational workspace endpoints.
 * Traceability: RF-017, AS-02, RNF-009, TASK-RBAC-02.
 */
@RestController
@RequestMapping("/api/v1/staff")
public class StaffController {

    private static final List<String> OPERATIONAL_SECTIONS = List.of(
        "network-and-schedules",
        "disruptions",
        "trip-capacity",
        "ticket-catalogue",
        "validation-activity"
    );

    /**
     * Returns the authenticated staff operator summary and available operational sections.
     *
     * @param user the authenticated staff principal
     * @return 200 OK with StaffOverviewDto
     */
    @GetMapping("/overview")
    @PreAuthorize("hasRole('STAFF')")
    public ResponseEntity<StaffOverviewDto> getOverview(@AuthenticationPrincipal User user) {
        if (user == null || !"staff".equalsIgnoreCase(user.getRole())) {
            throw new IllegalStateException("Verified staff principal is required");
        }
        StaffOverviewDto overview = new StaffOverviewDto(
            user.getId(),
            user.getName(),
            user.getEmail(),
            user.getRole(),
            OPERATIONAL_SECTIONS
        );
        return ResponseEntity.ok(overview);
    }
}
