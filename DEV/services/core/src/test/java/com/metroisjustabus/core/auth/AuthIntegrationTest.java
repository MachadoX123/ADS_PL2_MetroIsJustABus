package com.metroisjustabus.core.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.metroisjustabus.core.domain.User;
import com.metroisjustabus.core.domain.UserRepository;
import com.metroisjustabus.core.dto.RegisterRequestDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Executable Test Suite for User Account Creation.
 * Direct Traceability:
 * - Requirement: REQ-ACC-01, REQ-ACC-05, REQ-ACC-06, REQ-ACC-07
 * - Acceptance Scenario: Scenario 1 (Happy Path) from requirements.md
 * - Task: TASK-ACC-07 from tasks.md
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
    }

    @Test
    @DisplayName("Scenario 1: Unauthenticated visitor successfully registers as a passenger")
    void testSuccessfulPassengerRegistration() throws Exception {
        // 1. Arrange (Preconditions and Inputs)
        String rawPassword = "SecurePassword123";
        RegisterRequestDto requestPayload = new RegisterRequestDto(
            "carlos.mendes@example.com",
            rawPassword,
            "Carlos Mendes"
        );

        // 2. Act (Invoke real production endpoint)
        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(requestPayload)))
            
            // 3. Assert - Observable HTTP Outcomes (REQ-ACC-01, REQ-ACC-07)
            .andExpect(status().isCreated())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.user.id").isNotEmpty())
            .andExpect(jsonPath("$.user.email").value("carlos.mendes@example.com"))
            .andExpect(jsonPath("$.user.name").value("Carlos Mendes"))
            .andExpect(jsonPath("$.user.role").value("passenger"))
            .andExpect(jsonPath("$.user.createdAt").isNotEmpty())
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andExpect(jsonPath("$.token").isString())
            
            // Security Assertion: Ensure password/hash is NEVER leaked in the response
            .andExpect(jsonPath("$.password").doesNotExist())
            .andExpect(jsonPath("$.passwordHash").doesNotExist())
            .andExpect(jsonPath("$.password_hash").doesNotExist())
            .andExpect(jsonPath("$.user.password").doesNotExist())
            .andExpect(jsonPath("$.user.passwordHash").doesNotExist());

        // 4. Assert - Database Side Effects (REQ-ACC-05, REQ-ACC-06)
        Optional<User> savedUserOpt = userRepository.findByEmailIgnoreCase("carlos.mendes@example.com");
        assertThat(savedUserOpt).isPresent();

        User savedUser = savedUserOpt.get();
        assertThat(savedUser.getId()).isNotNull();
        assertThat(savedUser.getEmail()).isEqualTo("carlos.mendes@example.com");
        assertThat(savedUser.getName()).isEqualTo("Carlos Mendes");
        assertThat(savedUser.getRole()).isEqualTo("passenger");
        
        // Verify Password Security (Must be hashed with BCrypt, never plaintext)
        assertThat(savedUser.getPasswordHash()).isNotEqualTo(rawPassword);
        assertThat(passwordEncoder.matches(rawPassword, savedUser.getPasswordHash())).isTrue();
    }

    @Test
    @DisplayName("Scenario 2: Visitor attempts to register with an already registered email (case-insensitive conflict)")
    void testDuplicateEmailRegistration_RejectsWithConflict409() throws Exception {
        // 1. Arrange (Preconditions - Existing user registered with lowercase email)
        String originalPassword = "Password123";
        RegisterRequestDto initialUserPayload = new RegisterRequestDto(
            "carlos.mendes@example.com",
            originalPassword,
            "Carlos Mendes"
        );

        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(initialUserPayload)))
            .andExpect(status().isCreated());

        assertThat(userRepository.count()).isEqualTo(1);

        // 2. Act (Visitor submits duplicate email with UPPERCASE casing as per Gherkin Scenario 2)
        RegisterRequestDto duplicatePayload = new RegisterRequestDto(
            "CARLOS.MENDES@example.com",
            "DifferentPassword456",
            "Carlos Clone"
        );

        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(duplicatePayload)))

            // 3. Assert - Observable HTTP Outcomes (REQ-ACC-02 & conventions.md)
            .andExpect(status().isConflict())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.error.code").value("EMAIL_ALREADY_EXISTS"))
            .andExpect(jsonPath("$.error.message").value("An account with this email address already exists."))

            // Security Assertion: Ensure no tokens or credentials leak in conflict error
            .andExpect(jsonPath("$.token").doesNotExist())
            .andExpect(jsonPath("$.password").doesNotExist())
            .andExpect(jsonPath("$.passwordHash").doesNotExist())
            .andExpect(jsonPath("$.user").doesNotExist());

        // 4. Assert - Database Side Effects (State must remain strictly unchanged)
        assertThat(userRepository.count()).isEqualTo(1);

        User persistedOriginalUser = userRepository.findByEmailIgnoreCase("carlos.mendes@example.com").orElseThrow();
        assertThat(persistedOriginalUser.getName()).isEqualTo("Carlos Mendes");
        // Verify original password hash was NOT overwritten by the rejected attempt
        assertThat(passwordEncoder.matches(originalPassword, persistedOriginalUser.getPasswordHash())).isTrue();
        assertThat(passwordEncoder.matches("DifferentPassword456", persistedOriginalUser.getPasswordHash())).isFalse();
    }

    @Test
    @DisplayName("Scenario 2 (Edge Case): Registration with whitespace-padded email is normalized and rejected as duplicate")
    void testDuplicateEmailWithWhitespaceNormalization_RejectsWithConflict409() throws Exception {
        // 1. Arrange: Existing user
        userRepository.save(new User(
            "carlos.mendes@example.com",
            passwordEncoder.encode("Password123"),
            "Carlos Mendes",
            "passenger"
        ));

        // 2. Act: Attempt registration with leading/trailing spaces (REQ-ACC-09)
        RegisterRequestDto whitespaceEmailPayload = new RegisterRequestDto(
            "   carlos.mendes@example.com   ",
            "AnotherPassword789",
            "Carlos Whitespace"
        );

        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(whitespaceEmailPayload)))
            
            // 3. Assert: Normalized email triggers 409 Conflict
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error.code").value("EMAIL_ALREADY_EXISTS"))
            .andExpect(jsonPath("$.error.message").value("An account with this email address already exists."));

        assertThat(userRepository.count()).isEqualTo(1);
    }
}
