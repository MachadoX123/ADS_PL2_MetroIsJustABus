package com.metroisjustabus.core.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for user authentication and login.
 * Traceability: RF-057, Scenarios 1, 2, 3, 4, TASK-AUTH-01
 */
public record LoginRequestDto(
    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email address format")
    String email,

    @NotBlank(message = "Password is required")
    @Size(max = 128, message = "Password must not exceed 128 characters")
    String password
) {
    public LoginRequestDto {
        if (email != null) {
            email = email.trim().toLowerCase();
        }
    }
}
