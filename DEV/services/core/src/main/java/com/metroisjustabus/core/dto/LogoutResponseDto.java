package com.metroisjustabus.core.dto;

/**
 * Data Transfer Object for successful logout responses.
 *
 * Traceability: RF-058, TASK-AUTH-12
 */
public record LogoutResponseDto(
    String message
) {}
