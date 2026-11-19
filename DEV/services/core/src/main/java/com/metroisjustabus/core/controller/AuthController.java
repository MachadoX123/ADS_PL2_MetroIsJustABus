package com.metroisjustabus.core.controller;

import com.metroisjustabus.core.domain.User;
import com.metroisjustabus.core.dto.LoginRequestDto;
import com.metroisjustabus.core.dto.LoginResponseDto;
import com.metroisjustabus.core.dto.LogoutResponseDto;
import com.metroisjustabus.core.dto.RegisterRequestDto;
import com.metroisjustabus.core.dto.RegisterResponseDto;
import com.metroisjustabus.core.dto.UserSummaryDto;
import com.metroisjustabus.core.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing authentication and user registration endpoints.
 *
 * Traceability:
 * - REQ-ACC-01: Public registration endpoint.
 * - REQ-ACC-07: Returns HTTP 201 Created with user profile and signed JWT.
 * - Scenario 1: Acceptance scenario for successful registration.
 * - TASK-ACC-06: REST endpoint implementation.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * Registers a new passenger account.
     *
     * @param dto the validated registration request body
     * @return 201 Created with RegisterResponseDto
     */
    @PostMapping("/register")
    public ResponseEntity<RegisterResponseDto> register(@Valid @RequestBody RegisterRequestDto dto) {
        RegisterResponseDto response = authService.register(dto);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Authenticates an existing user (passenger or staff).
     * Traceability: RF-057, Scenarios 1, 4, TASK-AUTH-03
     *
     * @param dto the validated login credentials
     * @return 200 OK with LoginResponseDto containing signed JWT and user profile
     */
    @PostMapping("/login")
    public ResponseEntity<LoginResponseDto> login(@Valid @RequestBody LoginRequestDto dto) {
        LoginResponseDto response = authService.login(dto);
        return ResponseEntity.ok(response);
    }

    /**
     * Terminates an active user session by invalidating tokens server-side.
     * Traceability: RF-058, AS-31, TASK-AUTH-12
     *
     * @param user the authenticated User principal
     * @return 200 OK with LogoutResponseDto confirmation
     */
    @PostMapping("/logout")
    public ResponseEntity<LogoutResponseDto> logout(@AuthenticationPrincipal User user) {
        LogoutResponseDto response = authService.logout(user.getId());
        return ResponseEntity.ok(response);
    }

    /**
     * Returns the profile of the currently authenticated user.
     * Validates that the token's version is currently active in the database.
     * Traceability: RF-016, RF-058, AS-31, TASK-AUTH-14
     *
     * @param user the authenticated User principal
     * @return 200 OK with UserSummaryDto
     */
    @GetMapping("/me")
    public ResponseEntity<UserSummaryDto> getCurrentUser(@AuthenticationPrincipal User user) {
        UserSummaryDto summary = new UserSummaryDto(
            user.getId(),
            user.getEmail(),
            user.getName(),
            user.getRole(),
            user.getCreatedAt()
        );
        return ResponseEntity.ok(summary);
    }
}
