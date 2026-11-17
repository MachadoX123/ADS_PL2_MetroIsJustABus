package com.metroisjustabus.core.dto;

/**
 * Response payload returned upon successful user authentication.
 * Traceability: RF-057, Scenarios 1, TASK-AUTH-01
 */
public record LoginResponseDto(
    String token,
    UserSummaryDto user
) {}
