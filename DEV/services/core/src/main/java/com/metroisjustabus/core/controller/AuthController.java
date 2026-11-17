package com.metroisjustabus.core.controller;

import com.metroisjustabus.core.dto.LoginRequestDto;
import com.metroisjustabus.core.dto.LoginResponseDto;
import com.metroisjustabus.core.dto.RegisterRequestDto;
import com.metroisjustabus.core.dto.RegisterResponseDto;
import com.metroisjustabus.core.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
}
