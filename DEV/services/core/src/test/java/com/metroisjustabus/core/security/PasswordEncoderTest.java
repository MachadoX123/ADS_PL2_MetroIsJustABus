package com.metroisjustabus.core.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;

class PasswordEncoderTest {

    @Test
    @DisplayName("BCryptPasswordEncoder uses work factor 12 and verifies correct password (REQ-ACC-05)")
    void passwordEncoder_hashesWithBcryptCost12() {
        PasswordEncoder encoder = new SecurityConfig().passwordEncoder();

        String rawPassword = "StrongPassword123!";
        String encoded = encoder.encode(rawPassword);

        assertThat(encoded).isNotBlank();
        // Standard BCrypt hash prefix with work factor 12: $2a$12$ or $2b$12$
        assertThat(encoded).matches("^\\$2[ab]\\$12\\$.{53}$");
        assertThat(encoder.matches(rawPassword, encoded)).isTrue();
        assertThat(encoder.matches("WrongPassword", encoded)).isFalse();
    }
}
