package com.metroisjustabus.core.security;

import com.metroisjustabus.core.domain.User;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class JwtTokenProviderTest {

    private static final String TEST_SECRET = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970";
    private static final long TWENTY_FOUR_HOURS_MS = 86_400_000L;

    private JwtTokenProvider jwtTokenProvider;

    @BeforeEach
    void setUp() {
        jwtTokenProvider = new JwtTokenProvider(TEST_SECRET, TWENTY_FOUR_HOURS_MS);
    }

    @Test
    @DisplayName("Generated JWT contains correct claims, UUID subject, passenger role and 24h expiration (REQ-ACC-07)")
    void generateToken_containsExpectedClaimsAnd24hExpiration() {
        UUID userId = UUID.randomUUID();
        User user = new User(userId, "ana.costa@example.com", "hashed_pwd", "Ana Costa", "passenger", 1);

        Instant beforeCreation = Instant.now().minus(1, ChronoUnit.SECONDS);
        String token = jwtTokenProvider.generateToken(user);
        Instant afterCreation = Instant.now().plus(1, ChronoUnit.SECONDS);

        assertThat(token).isNotBlank();
        assertThat(jwtTokenProvider.validateToken(token)).isTrue();

        Claims claims = jwtTokenProvider.getClaimsFromToken(token);
        assertThat(claims.getSubject()).isEqualTo(userId.toString());
        assertThat(claims.get("email", String.class)).isEqualTo("ana.costa@example.com");
        assertThat(claims.get("role", String.class)).isEqualTo("passenger");
        assertThat(claims.get("ver", Integer.class)).isEqualTo(1);
        assertThat(jwtTokenProvider.getTokenVersionFromToken(token)).isEqualTo(1);

        // Verify expiration is strictly ~24 hours from issuance (within 5 seconds tolerance)
        Instant expiration = claims.getExpiration().toInstant();
        assertThat(expiration).isAfter(beforeCreation.plus(24, ChronoUnit.HOURS));
        assertThat(expiration).isBefore(afterCreation.plus(24, ChronoUnit.HOURS));
    }

    @Test
    @DisplayName("Validating a tampered token returns false")
    void validateToken_tamperedToken_returnsFalse() {
        User user = new User(UUID.randomUUID(), "test@example.com", "hashed", "Test", "passenger", 1);
        String validToken = jwtTokenProvider.generateToken(user);
        String tamperedToken = validToken.substring(0, validToken.length() - 5) + "abcde";

        assertThat(jwtTokenProvider.validateToken(tamperedToken)).isFalse();
    }
}
