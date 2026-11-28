package com.metroisjustabus.core.staff;

import java.util.List;
import java.util.UUID;

/**
 * Response payload for the staff workspace overview endpoint.
 * Traceability: RF-017, AS-02, TASK-RBAC-02.
 */
public record StaffOverviewDto(
    UUID operatorId,
    String name,
    String email,
    String role,
    List<String> sections
) { }
