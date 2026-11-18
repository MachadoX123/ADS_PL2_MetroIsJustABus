package com.metroisjustabus.core.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.metroisjustabus.core.domain.User;
import com.metroisjustabus.core.domain.UserRepository;
import com.metroisjustabus.core.dto.LoginRequestDto;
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
    void register_validPassengerRegistration_returns201Created() throws Exception {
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
    void register_duplicateEmailCaseInsensitive_rejectsWithConflict409() throws Exception {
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
            .andExpect(jsonPath("$.error.message").value("Unable to register with this email. If you already have an account, please try signing in."))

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
    void register_duplicateEmailWithWhitespace_rejectsWithConflict409() throws Exception {
        // 1. Arrange: Existing user
        String originalPassword = "Password123";
        userRepository.save(new User(
            "carlos.mendes@example.com",
            passwordEncoder.encode(originalPassword),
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
            
            // 3. Assert - Observable HTTP Outcomes (REQ-ACC-02, REQ-ACC-09 & conventions.md)
            .andExpect(status().isConflict())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.error.code").value("EMAIL_ALREADY_EXISTS"))
            .andExpect(jsonPath("$.error.message").value("Unable to register with this email. If you already have an account, please try signing in."))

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
        assertThat(passwordEncoder.matches("AnotherPassword789", persistedOriginalUser.getPasswordHash())).isFalse();
    }

    @Test
    @DisplayName("Scenario 3: Registration rejected due to short password (< 8 characters)")
    void register_shortPassword_rejectsWithBadRequest400() throws Exception {
        // 1. Arrange: Valid email but password with fewer than 8 characters (5 characters)
        RegisterRequestDto shortPasswordPayload = new RegisterRequestDto(
            "novo@example.com",
            "short",
            "Novo Utilizador"
        );

        // 2. Act: Send registration request
        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(shortPasswordPayload)))

            // 3. Assert: Observable HTTP Outcomes (REQ-ACC-04 & conventions.md)
            .andExpect(status().isBadRequest())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
            .andExpect(jsonPath("$.error.message").value("Password must be between 8 and 128 characters long"))
            .andExpect(jsonPath("$.token").doesNotExist())
            .andExpect(jsonPath("$.user").doesNotExist());

        // 4. Assert: Database State (Zero records created)
        assertThat(userRepository.count()).isZero();
        assertThat(userRepository.findByEmailIgnoreCase("novo@example.com")).isEmpty();
    }

    @Test
    @DisplayName("Scenario 3 (Edge Case): Registration rejected due to password exceeding 128 characters (DoS protection)")
    void register_longPasswordExceeds128Chars_rejectsWithBadRequest400() throws Exception {
        // 1. Arrange: Password with 129 characters
        String excessivelyLongPassword = "P".repeat(129);
        RegisterRequestDto longPasswordPayload = new RegisterRequestDto(
            "novo.long@example.com",
            excessivelyLongPassword,
            "Novo Utilizador"
        );

        // 2. Act: Send registration request
        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(longPasswordPayload)))

            // 3. Assert: Observable HTTP Outcomes (REQ-ACC-04 & conventions.md)
            .andExpect(status().isBadRequest())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
            .andExpect(jsonPath("$.error.message").value("Password must be between 8 and 128 characters long"))
            .andExpect(jsonPath("$.token").doesNotExist())
            .andExpect(jsonPath("$.user").doesNotExist());

        // 4. Assert: Database State (Zero records created, specific email not persisted)
        assertThat(userRepository.count()).isZero();
        assertThat(userRepository.findByEmailIgnoreCase("novo.long@example.com")).isEmpty();
    }

    @Test
    @DisplayName("Scenario 4: Registration rejected due to invalid email format (missing '@' and domain)")
    void register_invalidEmailFormat_rejectsWithBadRequest400() throws Exception {
        // 1. Arrange: Malformed email as specified in Gherkin Scenario 4
        RegisterRequestDto invalidEmailPayload = new RegisterRequestDto(
            "not-an-email",
            "ValidPassword123",
            "Invalid Email User"
        );

        // 2. Act: Send registration request
        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(invalidEmailPayload)))

            // 3. Assert: Observable HTTP Outcomes (REQ-ACC-03 & conventions.md)
            .andExpect(status().isBadRequest())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
            .andExpect(jsonPath("$.error.message").value("Invalid email address format"))
            .andExpect(jsonPath("$.token").doesNotExist())
            .andExpect(jsonPath("$.user").doesNotExist())
            .andExpect(jsonPath("$.password").doesNotExist());

        // 4. Assert: Database State (Zero records created, email not persisted)
        assertThat(userRepository.count()).isZero();
        assertThat(userRepository.findByEmailIgnoreCase("not-an-email")).isEmpty();
    }

    @Test
    @DisplayName("Scenario 4 (Edge Case): Registration rejected due to missing local part before '@'")
    void register_missingLocalPartEmailFormat_rejectsWithBadRequest400() throws Exception {
        // 1. Arrange: Malformed email missing username before '@'
        RegisterRequestDto missingLocalPartPayload = new RegisterRequestDto(
            "@example.com",
            "ValidPassword123",
            "Invalid Email User"
        );

        // 2. Act: Send registration request
        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(missingLocalPartPayload)))

            // 3. Assert: Observable HTTP Outcomes (REQ-ACC-03 & conventions.md)
            .andExpect(status().isBadRequest())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
            .andExpect(jsonPath("$.error.message").value("Invalid email address format"))
            .andExpect(jsonPath("$.token").doesNotExist())
            .andExpect(jsonPath("$.user").doesNotExist())
            .andExpect(jsonPath("$.password").doesNotExist());

        // 4. Assert: Database State (Zero records created, email not persisted)
        assertThat(userRepository.count()).isZero();
        assertThat(userRepository.findByEmailIgnoreCase("@example.com")).isEmpty();
    }

    // ==========================================
    // RF-057 Login Integration Tests (TASK-AUTH-04)
    // ==========================================

    @Test
    @DisplayName("login: Valid credentials return 200 OK with signed JWT and user profile (RF-057, Scenario 1)")
    void login_validPassengerCredentials_returns200WithJwtAndProfile() throws Exception {
        // 1. Arrange: Seed registered passenger in database
        String rawPassword = "SecurePassword123!";
        User seededUser = new User(
            "maria.santos@example.com",
            passwordEncoder.encode(rawPassword),
            "Maria Santos",
            "passenger"
        );
        userRepository.save(seededUser);

        LoginRequestDto loginRequest = new LoginRequestDto("maria.santos@example.com", rawPassword);

        // 2. Act: POST /api/v1/auth/login
        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(loginRequest)))

            // 3. Assert: 200 OK with token and user summary
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.token").isString())
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andExpect(jsonPath("$.user.id").isNotEmpty())
            .andExpect(jsonPath("$.user.email").value("maria.santos@example.com"))
            .andExpect(jsonPath("$.user.name").value("Maria Santos"))
            .andExpect(jsonPath("$.user.role").value("passenger"))
            .andExpect(jsonPath("$.user.createdAt").isNotEmpty())
            // Security: no password leakage
            .andExpect(jsonPath("$.password").doesNotExist())
            .andExpect(jsonPath("$.passwordHash").doesNotExist())
            .andExpect(jsonPath("$.user.password").doesNotExist())
            .andExpect(jsonPath("$.user.passwordHash").doesNotExist());
    }

    @Test
    @DisplayName("login: Incorrect password returns 401 Unauthorized with INVALID_CREDENTIALS (RF-057, Scenario 2)")
    void login_incorrectPassword_returns401WithInvalidCredentialsCode() throws Exception {
        // 1. Arrange: Seed user
        User seededUser = new User(
            "maria.santos@example.com",
            passwordEncoder.encode("RealPassword123!"),
            "Maria Santos",
            "passenger"
        );
        userRepository.save(seededUser);

        LoginRequestDto wrongPasswordRequest = new LoginRequestDto("maria.santos@example.com", "WrongPassword999!");

        // 2. Act: POST /api/v1/auth/login with wrong password
        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(wrongPasswordRequest)))

            // 3. Assert: 401 Unauthorized
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"))
            .andExpect(jsonPath("$.error.message").value("Invalid email or password"))
            .andExpect(jsonPath("$.token").doesNotExist())
            .andExpect(jsonPath("$.user").doesNotExist());
    }

    @Test
    @DisplayName("login: Unregistered email returns 401 Unauthorized with generic message (RF-057, Scenario 3)")
    void login_unregisteredEmail_returns401WithInvalidCredentialsCode() throws Exception {
        // 1. Arrange: No users in DB
        LoginRequestDto unregisteredRequest = new LoginRequestDto("nonexistent@example.com", "SomePassword123!");

        // 2. Act: POST /api/v1/auth/login
        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(unregisteredRequest)))

            // 3. Assert: 401 with identical generic error (anti-enumeration)
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"))
            .andExpect(jsonPath("$.error.message").value("Invalid email or password"))
            .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    @DisplayName("login: Invalid email format returns 400 Bad Request with VALIDATION_ERROR (RF-057, Scenario 4)")
    void login_invalidEmailFormat_returns400WithValidationError() throws Exception {
        // 1. Arrange: Malformed email
        LoginRequestDto invalidEmailRequest = new LoginRequestDto("not-an-email", "ValidPassword123!");

        // 2. Act: POST /api/v1/auth/login
        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(invalidEmailRequest)))

            // 3. Assert: 400 Bad Request
            .andExpect(status().isBadRequest())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
            .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    @DisplayName("logout: Authenticated user calling logout increments token_version and returns 200 OK (RF-058, TASK-AUTH-13)")
    void logout_authenticatedUser_incrementsTokenVersionAndReturns200() throws Exception {
        // 1. Arrange: Create user and login to obtain valid token
        User user = new User("passenger@example.com", passwordEncoder.encode("Password123!"), "Jane Doe", "passenger");
        userRepository.save(user);

        String loginResponseJson = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoginRequestDto("passenger@example.com", "Password123!"))))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();

        String token = objectMapper.readTree(loginResponseJson).get("token").asText();

        // 2. Act: Call POST /api/v1/auth/logout with Bearer token
        mockMvc.perform(post("/api/v1/auth/logout")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.message").value("Successfully logged out"));

        // 3. Assert: DB token_version incremented
        User updatedUser = userRepository.findByEmailIgnoreCase("passenger@example.com").orElseThrow();
        assertThat(updatedUser.getTokenVersion()).isEqualTo(2);
    }

    @Test
    @DisplayName("logout: Replaying revoked token after logout returns 401 INVALID_TOKEN (RF-058, AS-31, TASK-AUTH-13)")
    void authenticatedEndpoint_replayingRevokedTokenAfterLogout_returns401InvalidToken() throws Exception {
        // 1. Arrange: Login to get token
        User user = new User("alice@example.com", passwordEncoder.encode("SecretPass123!"), "Alice", "passenger");
        userRepository.save(user);

        String loginResponseJson = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoginRequestDto("alice@example.com", "SecretPass123!"))))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();

        String oldToken = objectMapper.readTree(loginResponseJson).get("token").asText();

        // 2. Logout (increments token version in DB)
        mockMvc.perform(post("/api/v1/auth/logout")
                .header("Authorization", "Bearer " + oldToken))
            .andExpect(status().isOk());

        // 3. Act & Assert: Replaying the old token must be rejected with 401 INVALID_TOKEN
        mockMvc.perform(post("/api/v1/auth/logout")
                .header("Authorization", "Bearer " + oldToken))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.error.code").value("INVALID_TOKEN"))
            .andExpect(jsonPath("$.error.message").value("Token has been revoked or expired"));
    }

    @Test
    @DisplayName("logout: Calling logout without Authorization header returns 401 UNAUTHORIZED (RF-058, TASK-AUTH-13)")
    void logout_withoutToken_returns401Unauthorized() throws Exception {
        mockMvc.perform(post("/api/v1/auth/logout"))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }
}
