package com.metroisjustabus.core.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.metroisjustabus.core.domain.User;
import com.metroisjustabus.core.domain.UserRepository;
import com.metroisjustabus.core.dto.LoginRequestDto;
import com.metroisjustabus.core.dto.LoginResponseDto;
import com.metroisjustabus.core.dto.LogoutResponseDto;
import com.metroisjustabus.core.dto.RegisterRequestDto;
import com.metroisjustabus.core.dto.RegisterResponseDto;
import com.metroisjustabus.core.dto.UserSummaryDto;
import com.metroisjustabus.core.security.JwtAuthenticationFilter;
import com.metroisjustabus.core.security.JwtTokenProvider;
import com.metroisjustabus.core.security.SecurityConfig;
import com.metroisjustabus.core.service.AuthService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AuthService authService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private UserRepository userRepository;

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
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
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

    @Test
    @DisplayName("POST /api/v1/auth/login with valid payload returns HTTP 200 OK")
    void login_validPayload_returns200Ok() throws Exception {
        UUID userId = UUID.randomUUID();
        UserSummaryDto userSummary = new UserSummaryDto(
            userId,
            "carlos.mendes@example.com",
            "Carlos Mendes",
            "passenger",
            Instant.now()
        );
        LoginResponseDto responseDto = new LoginResponseDto("mock.login.jwt", userSummary);
        when(authService.login(any(LoginRequestDto.class))).thenReturn(responseDto);

        LoginRequestDto requestPayload = new LoginRequestDto("carlos.mendes@example.com", "Password123!");

        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(requestPayload)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").value("mock.login.jwt"))
            .andExpect(jsonPath("$.user.email").value("carlos.mendes@example.com"));
    }

    @Test
    @DisplayName("POST /api/v1/auth/logout with authenticated user returns HTTP 200 OK (RF-058, TASK-AUTH-12)")
    void logout_authenticatedUser_returns200Ok() throws Exception {
        UUID userId = UUID.randomUUID();
        User mockUser = new User(userId, "carlos.mendes@example.com", "hash", "Carlos Mendes", "passenger", 1);
        when(authService.logout(userId)).thenReturn(new LogoutResponseDto("Successfully logged out"));

        mockMvc.perform(post("/api/v1/auth/logout")
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication(
                    new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(mockUser, null, java.util.List.of())
                )))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.message").value("Successfully logged out"));
    }

    @Test
    @DisplayName("POST /api/v1/auth/logout without authentication returns HTTP 401 Unauthorized (RF-058)")
    void logout_withoutAuthentication_returns401Unauthorized() throws Exception {
        mockMvc.perform(post("/api/v1/auth/logout"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/v1/auth/me with authenticated user returns HTTP 200 OK with user profile (RF-016, RF-058)")
    void getCurrentUser_authenticatedUser_returns200Ok() throws Exception {
        UUID userId = UUID.randomUUID();
        User mockUser = new User(userId, "carlos.mendes@example.com", "hash", "Carlos Mendes", "passenger", 1);

        mockMvc.perform(get("/api/v1/auth/me")
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication(
                    new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(mockUser, null, java.util.List.of())
                )))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.email").value("carlos.mendes@example.com"))
            .andExpect(jsonPath("$.name").value("Carlos Mendes"))
            .andExpect(jsonPath("$.role").value("passenger"));
    }

    @Test
    @DisplayName("GET /api/v1/auth/me without authentication returns HTTP 401 Unauthorized (RF-016)")
    void getCurrentUser_withoutAuthentication_returns401Unauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
            .andExpect(status().isUnauthorized());
    }
}
