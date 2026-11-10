package com.metroisjustabus.core.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Public summary of a user.
 * Explicitly excludes sensitive fields such as passwordHash.
 * Traceability: REQ-ACC-01, REQ-ACC-07, TASK-ACC-04
 */
public record UserSummaryDto(
    UUID id,
    String email,
    String name,
    String role,
    Instant createdAt
) {}

