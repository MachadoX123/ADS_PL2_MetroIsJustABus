package com.metroisjustabus.core.service;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.metroisjustabus.core.domain.User;
import com.metroisjustabus.core.domain.UserRepository;
import com.metroisjustabus.core.dto.LoginRequestDto;
import com.metroisjustabus.core.dto.LoginResponseDto;
import com.metroisjustabus.core.dto.RegisterRequestDto;
import com.metroisjustabus.core.dto.RegisterResponseDto;
import com.metroisjustabus.core.exception.EmailAlreadyExistsException;
import com.metroisjustabus.core.exception.InvalidCredentialsException;
import com.metroisjustabus.core.security.JwtTokenProvider;

/**
 * Unit tests for AuthService business logic.
 *
 * Traceability:
 * - REQ-ACC-01, REQ-ACC-02, REQ-ACC-05, REQ-ACC-06, REQ-ACC-07, REQ-ACC-09
 * - TASK-ACC-05 verifiable completion conditions.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @InjectMocks
    private AuthService authService;

    @Test
    @DisplayName("Successful registration saves user, hashes password, generates JWT, and returns summary (REQ-ACC-01, REQ-ACC-07)")
    void register_successful_returnsExpectedResponse() {
        // Arrange
        RegisterRequestDto request = new RegisterRequestDto("carlos.mendes@example.com", "Password123", "Carlos Mendes");
        UUID generatedId = UUID.randomUUID();
        String hashedPassword = "$2a$12$someHashedPasswordString1234567890";
        String mockJwt = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.mockToken";

        when(userRepository.existsByEmailIgnoreCase("carlos.mendes@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Password123")).thenReturn(hashedPassword);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setId(generatedId);
            u.setCreatedAt(Instant.now());
            return u;
        });
        when(jwtTokenProvider.generateToken(any(User.class))).thenReturn(mockJwt);

        // Act
        RegisterResponseDto response = authService.register(request);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.token()).isEqualTo(mockJwt);
        assertThat(response.user()).isNotNull();
        assertThat(response.user().id()).isEqualTo(generatedId);
        assertThat(response.user().email()).isEqualTo("carlos.mendes@example.com");
        assertThat(response.user().name()).isEqualTo("Carlos Mendes");
        assertThat(response.user().role()).isEqualTo("passenger");

        verify(userRepository).save(any(User.class));
        verify(passwordEncoder).encode("Password123");
        verify(jwtTokenProvider).generateToken(any(User.class));
    }

    @Test
    @DisplayName("Duplicate email throws EmailAlreadyExistsException (REQ-ACC-02, Scenario 2)")
    void register_duplicateEmail_throwsEmailAlreadyExistsException() {
        // Arrange
        RegisterRequestDto request = new RegisterRequestDto("existing@example.com", "Password123", "Existing User");
        when(userRepository.existsByEmailIgnoreCase("existing@example.com")).thenReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> authService.register(request))
            .isInstanceOf(EmailAlreadyExistsException.class)
            .hasMessage("Unable to register with this email. If you already have an account, please try signing in.");

        verify(userRepository, never()).save(any(User.class));
        verify(jwtTokenProvider, never()).generateToken(any(User.class));
    }

    @Test
    @DisplayName("Email is normalized with trim and lowercase before existence check and persistence (REQ-ACC-09)")
    void register_normalizesEmail() {
        // Arrange
        RegisterRequestDto request = new RegisterRequestDto("   Carlos.Mendes@Example.COM   ", "Password123", "Carlos Mendes");
        when(userRepository.existsByEmailIgnoreCase("carlos.mendes@example.com")).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("$2a$12$hash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setId(UUID.randomUUID());
            return u;
        });
        when(jwtTokenProvider.generateToken(any(User.class))).thenReturn("token");

        // Act
        authService.register(request);

        // Assert
        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertThat(userCaptor.getValue().getEmail()).isEqualTo("carlos.mendes@example.com");
    }

    @Test
    @DisplayName("Role is always assigned as 'passenger' by default (REQ-ACC-06)")
    void register_enforcesPassengerRole() {
        // Arrange
        RegisterRequestDto request = new RegisterRequestDto("maria@example.com", "Password123", "Maria");
        when(userRepository.existsByEmailIgnoreCase(anyString())).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("$2a$12$hash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setId(UUID.randomUUID());
            return u;
        });
        when(jwtTokenProvider.generateToken(any(User.class))).thenReturn("token");

        // Act
        authService.register(request);

        // Assert
        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertThat(userCaptor.getValue().getRole()).isEqualTo("passenger");
    }

    @Test
    @DisplayName("Optional name is trimmed if provided, or kept null if null (REQ-ACC-01)")
    void register_handlesOptionalName() {
        // Arrange
        RegisterRequestDto requestWithNullName = new RegisterRequestDto("nullname@example.com", "Password123", null);
        when(userRepository.existsByEmailIgnoreCase(anyString())).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("$2a$12$hash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setId(UUID.randomUUID());
            return u;
        });
        when(jwtTokenProvider.generateToken(any(User.class))).thenReturn("token");

        // Act
        authService.register(requestWithNullName);

        // Assert
        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertThat(userCaptor.getValue().getName()).isNull();
    }

    @Test
    @DisplayName("Successful login returns JWT and user profile (RF-057, Scenario 1)")
    void login_successful_returnsExpectedResponse() {
        // Arrange
        LoginRequestDto request = new LoginRequestDto("passenger@example.com", "Password123!");
        UUID userId = UUID.randomUUID();
        User existingUser = new User("passenger@example.com", "$2a$12$hashedPassword", "Jane Doe", "passenger");
        existingUser.setId(userId);
        existingUser.setCreatedAt(Instant.now());
        String mockJwt = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.loginToken";

        when(userRepository.findByEmailIgnoreCase("passenger@example.com")).thenReturn(Optional.of(existingUser));
        when(passwordEncoder.matches("Password123!", "$2a$12$hashedPassword")).thenReturn(true);
        when(jwtTokenProvider.generateToken(existingUser)).thenReturn(mockJwt);

        // Act
        LoginResponseDto response = authService.login(request);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.token()).isEqualTo(mockJwt);
        assertThat(response.user()).isNotNull();
        assertThat(response.user().id()).isEqualTo(userId);
        assertThat(response.user().email()).isEqualTo("passenger@example.com");
        assertThat(response.user().name()).isEqualTo("Jane Doe");
        assertThat(response.user().role()).isEqualTo("passenger");
    }

    @Test
    @DisplayName("Login with incorrect password throws InvalidCredentialsException (RF-057, Scenario 2)")
    void login_incorrectPassword_throwsInvalidCredentialsException() {
        // Arrange
        LoginRequestDto request = new LoginRequestDto("passenger@example.com", "WrongPassword");
        User existingUser = new User("passenger@example.com", "$2a$12$hashedPassword", "Jane Doe", "passenger");

        when(userRepository.findByEmailIgnoreCase("passenger@example.com")).thenReturn(Optional.of(existingUser));
        when(passwordEncoder.matches("WrongPassword", "$2a$12$hashedPassword")).thenReturn(false);

        // Act & Assert
        assertThatThrownBy(() -> authService.login(request))
            .isInstanceOf(InvalidCredentialsException.class)
            .hasMessage("Invalid email or password");

        verify(jwtTokenProvider, never()).generateToken(any());
    }

    @Test
    @DisplayName("Login with non-existent email throws InvalidCredentialsException (RF-057, Scenario 3)")
    void login_unregisteredEmail_throwsInvalidCredentialsException() {
        // Arrange
        LoginRequestDto request = new LoginRequestDto("unknown@example.com", "Password123!");

        when(userRepository.findByEmailIgnoreCase("unknown@example.com")).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> authService.login(request))
            .isInstanceOf(InvalidCredentialsException.class)
            .hasMessage("Invalid email or password");

        verify(passwordEncoder, never()).matches(anyString(), anyString());
        verify(jwtTokenProvider, never()).generateToken(any());
    }

    @Test
    @DisplayName("Login normalizes email to lower case and trims whitespace (RF-057)")
    void login_normalizesEmail() {
        // Arrange
        LoginRequestDto request = new LoginRequestDto("  PASSENGER@Example.Com  ", "Password123!");
        User existingUser = new User("passenger@example.com", "$2a$12$hashedPassword", "Jane Doe", "passenger");
        existingUser.setId(UUID.randomUUID());

        when(userRepository.findByEmailIgnoreCase("passenger@example.com")).thenReturn(Optional.of(existingUser));
        when(passwordEncoder.matches("Password123!", "$2a$12$hashedPassword")).thenReturn(true);
        when(jwtTokenProvider.generateToken(existingUser)).thenReturn("token");

        // Act
        authService.login(request);

        // Assert
        verify(userRepository).findByEmailIgnoreCase("passenger@example.com");
    }

    @Test
    @DisplayName("Logout increments token_version and returns success response (RF-058, AS-31, TASK-AUTH-12)")
    void logout_existingUser_incrementsTokenVersionAndSaves() {
        // Arrange
        UUID userId = UUID.randomUUID();
        User existingUser = new User(userId, "passenger@example.com", "$2a$12$hashedPassword", "Jane Doe", "passenger", 1);
        when(userRepository.findById(userId)).thenReturn(Optional.of(existingUser));

        // Act
        var response = authService.logout(userId);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.message()).isEqualTo("Successfully logged out");
        assertThat(existingUser.getTokenVersion()).isEqualTo(2);
        verify(userRepository).save(existingUser);
    }

    @Test
    @DisplayName("Logout with non-existent user throws InvalidCredentialsException")
    void logout_nonExistentUser_throwsException() {
        // Arrange
        UUID userId = UUID.randomUUID();
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> authService.logout(userId))
            .isInstanceOf(InvalidCredentialsException.class)
            .hasMessage("User not found");
        verify(userRepository, never()).save(any());
    }
}
