package com.metroisjustabus.core.service;

import com.metroisjustabus.core.domain.User;
import com.metroisjustabus.core.domain.UserRepository;
import com.metroisjustabus.core.dto.LoginRequestDto;
import com.metroisjustabus.core.dto.LoginResponseDto;
import com.metroisjustabus.core.dto.LogoutResponseDto;
import com.metroisjustabus.core.dto.RegisterRequestDto;
import com.metroisjustabus.core.dto.RegisterResponseDto;
import com.metroisjustabus.core.dto.UserSummaryDto;
import com.metroisjustabus.core.exception.EmailAlreadyExistsException;
import com.metroisjustabus.core.exception.InvalidCredentialsException;
import com.metroisjustabus.core.security.JwtTokenProvider;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Service managing user authentication and account registration workflows.
 *
 * Traceability:
 * - REQ-ACC-01: Public user registration.
 * - REQ-ACC-02: Global case-insensitive email uniqueness enforcement.
 * - REQ-ACC-05: BCrypt password hashing.
 * - REQ-ACC-06: Default role assignment ("passenger").
 * - REQ-ACC-07: JWT token issuance with user profile summary.
 * - REQ-ACC-09: Email normalization (trim + toLowerCase).
 * - TASK-ACC-05: Core service business logic.
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    public AuthService(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        JwtTokenProvider jwtTokenProvider
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    /**
     * Registers a new passenger account.
     *
     * @param request the validated registration request payload
     * @return RegisterResponseDto containing user summary and a signed 24h JWT token
     * @throws EmailAlreadyExistsException if the normalized email is already registered
     */
    @Transactional
    public RegisterResponseDto register(RegisterRequestDto request) {
        // 1. REQ-ACC-09: Normalize email (trim whitespace and convert to lowercase)
        String normalizedEmail = request.email().trim().toLowerCase();

        // 2. REQ-ACC-02: Enforce global email uniqueness (case-insensitive check)
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new EmailAlreadyExistsException("Unable to register with this email. If you already have an account, please try signing in.");
        }

        // 3. REQ-ACC-05: Secure one-way password hashing using BCrypt (work factor 12)
        String passwordHash = passwordEncoder.encode(request.password());

        // 4. Sanitize optional name (trim if present, otherwise null)
        String name = request.name() != null ? request.name().trim() : null;

        // 5. REQ-ACC-06: Strict passenger role assignment (prevents privilege escalation)
        User user = new User(normalizedEmail, passwordHash, name, "passenger");

        // 6. REQ-ACC-01: Persist user in database (UUID generated automatically)
        User savedUser = userRepository.save(user);

        // 7. REQ-ACC-07: Issue signed 24h JWT authentication token
        String token = jwtTokenProvider.generateToken(savedUser);

        // 8. Return response excluding sensitive fields (zero plaintext password leakage)
        UserSummaryDto userSummary = new UserSummaryDto(
            savedUser.getId(),
            savedUser.getEmail(),
            savedUser.getName(),
            savedUser.getRole(),
            savedUser.getCreatedAt()
        );

        return new RegisterResponseDto(userSummary, token);
    }

    /**
     * Authenticates a user (passenger or staff) via email and password credentials.
     *
     * @param request the validated login request payload
     * @return LoginResponseDto containing signed 24h JWT token and user summary
     * @throws InvalidCredentialsException if the email is not found or password does not match
     */
    @Transactional(readOnly = true)
    public LoginResponseDto login(LoginRequestDto request) {
        String normalizedEmail = request.email().trim().toLowerCase();

        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
            .orElseThrow(() -> new InvalidCredentialsException("Invalid email or password"));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException("Invalid email or password");
        }

        String token = jwtTokenProvider.generateToken(user);

        UserSummaryDto userSummary = new UserSummaryDto(
            user.getId(),
            user.getEmail(),
            user.getName(),
            user.getRole(),
            user.getCreatedAt()
        );

        return new LoginResponseDto(token, userSummary);
    }

    /**
     * Terminates an active user session by incrementing the user's token version in the database.
     * This invalidates all tokens previously issued for this user (RF-058, AS-31).
     *
     * @param userId the UUID of the authenticated user
     * @return LogoutResponseDto confirmation message
     */
    @Transactional
    public LogoutResponseDto logout(UUID userId) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new InvalidCredentialsException("User not found"));

        user.setTokenVersion(user.getTokenVersion() + 1);
        userRepository.save(user);

        return new LogoutResponseDto("Successfully logged out");
    }
}
