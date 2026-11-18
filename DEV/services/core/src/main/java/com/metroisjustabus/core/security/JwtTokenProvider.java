package com.metroisjustabus.core.security;

import com.metroisjustabus.core.domain.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * JWT Token Provider responsible for issuing and verifying authentication tokens.
 * Issues signed tokens using HMAC-SHA256 with 24-hour expiration.
 *
 * Traceability: REQ-ACC-07, RNF-009, TASK-ACC-03
 */
@Component
public class JwtTokenProvider {

    private final SecretKey signingKey;
    private final long expirationMs;

    public JwtTokenProvider(
        @Value("${jwt.secret}") String jwtSecret,
        @Value("${jwt.expiration-ms:86400000}") long expirationMs
    ) {
        if (jwtSecret == null || jwtSecret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException("JWT secret key must be at least 256 bits (32 bytes)");
        }
        this.signingKey = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = expirationMs;
    }

    /**
     * Generates a signed JWT token for the specified user.
     * Contains standard claims: sub (user UUID), email, role ("passenger"), iat, and exp (24h).
     */
    public String generateToken(User user) {
        Instant now = Instant.now();
        Instant expiry = now.plusMillis(expirationMs);

        return Jwts.builder()
            .subject(user.getId() != null ? user.getId().toString() : UUID.randomUUID().toString())
            .claim("email", user.getEmail())
            .claim("role", user.getRole() != null ? user.getRole() : "passenger")
            .claim("ver", user.getTokenVersion())
            .issuedAt(Date.from(now))
            .expiration(Date.from(expiry))
            .signWith(signingKey)
            .compact();
    }

    /**
     * Validates signature and expiration of a JWT token.
     */
    public boolean validateToken(String token) {
        try {
            Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * Extracts all claims from a signed JWT token.
     */
    public Claims getClaimsFromToken(String token) {
        return Jwts.parser()
            .verifyWith(signingKey)
            .build()
            .parseSignedClaims(token)
            .getPayload();
    }

    /**
     * Extracts the subject (User UUID string) from the token.
     */
    public String getUserIdFromToken(String token) {
        return getClaimsFromToken(token).getSubject();
    }

    /**
     * Extracts the role claim from the token.
     */
    public String getRoleFromToken(String token) {
        return getClaimsFromToken(token).get("role", String.class);
    }

    /**
     * Extracts the token version (ver claim) from the token.
     */
    public Integer getTokenVersionFromToken(String token) {
        return getClaimsFromToken(token).get("ver", Integer.class);
    }
}
