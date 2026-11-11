package com.metroisjustabus.core.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for user account creation.
 * Traceability: REQ-ACC-01, REQ-ACC-03, REQ-ACC-04, REQ-ACC-09, TASK-ACC-04
 */
public record RegisterRequestDto(
    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email address format")
    String email,

    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 128, message = "Password must be between 8 and 128 characters long")
    String password,

    @Size(max = 100, message = "Name must not exceed 100 characters")
    String name
) {
    public RegisterRequestDto {
        if (email != null) {
            email = email.trim().toLowerCase();
        }
        if (name != null) {
            name = name.trim();
        }
    }
}
