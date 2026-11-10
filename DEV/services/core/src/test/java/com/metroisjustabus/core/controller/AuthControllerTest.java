package com.metroisjustabus.core.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.metroisjustabus.core.dto.RegisterRequestDto;
import com.metroisjustabus.core.dto.RegisterResponseDto;
import com.metroisjustabus.core.dto.UserSummaryDto;
import com.metroisjustabus.core.security.SecurityConfig;
import com.metroisjustabus.core.service.AuthService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Spring MVC slice test for AuthController.
 *
 * Traceability:
 * - REQ-ACC-01, REQ-ACC-07, Scenario 1
 * - TASK-ACC-06 verifiable completion condition.
 */
@WebMvcTest(AuthController.class)
@Import(SecurityConfig.class)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AuthService authService;

    @Test
    @DisplayName("POST /api/v1/auth/register with valid payload returns HTTP 201 Created and user summary (REQ-ACC-01, REQ-ACC-07)")
    void register_validPayload_returns201Created() throws Exception {
        UUID userId = UUID.randomUUID();
        UserSummaryDto userSummary = new UserSummaryDto(
            userId,
            "carlos.mendes@example.com",
            "Carlos Mendes",
            "passenger",
            Instant.now()
        );
        RegisterResponseDto expectedResponse = new RegisterResponseDto(userSummary, "mock.jwt.token");

        when(authService.register(any(RegisterRequestDto.class))).thenReturn(expectedResponse);

        RegisterRequestDto requestPayload = new RegisterRequestDto(
            "carlos.mendes@example.com",
            "Password123",
            "Carlos Mendes"
        );

        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(requestPayload)))
            .andExpect(status().isCreated())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.token").value("mock.jwt.token"))
            .andExpect(jsonPath("$.user.id").value(userId.toString()))
            .andExpect(jsonPath("$.user.email").value("carlos.mendes@example.com"))
            .andExpect(jsonPath("$.user.name").value("Carlos Mendes"))
            .andExpect(jsonPath("$.user.role").value("passenger"))
            .andExpect(jsonPath("$.user.createdAt").isNotEmpty());
    }

    @Test
    @DisplayName("POST /api/v1/auth/register with invalid payload returns HTTP 400 Bad Request (REQ-ACC-04)")
    void register_invalidPayload_returns400BadRequest() throws Exception {
        RegisterRequestDto invalidPayload = new RegisterRequestDto(
            "not-an-email",
            "short",
            "Carlos Mendes"
        );

        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(invalidPayload)))
            .andExpect(status().isBadRequest());
    }
}
