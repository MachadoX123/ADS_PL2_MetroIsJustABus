package com.metroisjustabus.core.dto;

/**
 * Response payload returned upon successful account registration.
 * Traceability: REQ-ACC-01, REQ-ACC-07, TASK-ACC-04
 */
public record RegisterResponseDto(
    UserSummaryDto user,
    String token
) {}

