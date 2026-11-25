package com.metroisjustabus.ticketing.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Set;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** First gate: verify Core-compatible HMAC JWT locally before contacting Core. */
@Component
public class TicketingJwtVerifier {

    private static final Set<String> APPROVED_ALGORITHMS = Set.of("HS256", "HS384", "HS512");
    private final SecretKey signingKey;

    public TicketingJwtVerifier(@Value("${jwt.secret}") String jwtSecret) {
        if (jwtSecret == null || jwtSecret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException("JWT secret must be at least 32 bytes");
        }
        signingKey = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
    }

    public VerifiedClaims verify(String jwt) {
        try {
            var signed = Jwts.parser().verifyWith(signingKey).build().parseSignedClaims(jwt);
            if (!APPROVED_ALGORITHMS.contains(signed.getHeader().getAlgorithm())) {
                return null;
            }
            Claims claims = signed.getPayload();
            String sub = claims.getSubject();
            String role = claims.get("role", String.class);
            Integer version = claims.get("ver", Integer.class);
            Date expiry = claims.getExpiration();
            if (sub == null || role == null || version == null || version < 0
                    || expiry == null || !expiry.after(new Date())
                    || !(role.equals("passenger") || role.equals("staff"))) {
                return null;
            }
            return new VerifiedClaims(UUID.fromString(sub), role);
        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
    }

    public record VerifiedClaims(UUID userId, String role) { }
}
