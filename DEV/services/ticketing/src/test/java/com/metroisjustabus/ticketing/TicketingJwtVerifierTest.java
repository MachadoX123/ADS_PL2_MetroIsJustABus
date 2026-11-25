package com.metroisjustabus.ticketing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.metroisjustabus.ticketing.security.TicketingJwtVerifier;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Core's signWith(key) picks HMAC strength from key length; do not pin HS256. */
class TicketingJwtVerifierTest {

    @Test
    void coreCompatibleLongSecret_Hs512Signature_IsAccepted() {
        String secret = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        String token = Jwts.builder().subject(id.toString())
                .claim("role", "passenger").claim("ver", 0)
                .issuedAt(Date.from(now)).expiration(Date.from(now.plusSeconds(600)))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8))).compact();
        var verified = new TicketingJwtVerifier(secret).verify(token);
        assertNotNull(verified);
        assertEquals(id, verified.userId());
        assertEquals("passenger", verified.role());
        assertNull(new TicketingJwtVerifier("zzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzz")
                .verify(token));
    }

    @Test
    void missingVersionClaim_IsRejected() {
        String secret = "0123456789abcdef0123456789abcdef";
        Instant now = Instant.now();
        String token = Jwts.builder().subject(UUID.randomUUID().toString())
                .claim("role", "passenger")
                .issuedAt(Date.from(now)).expiration(Date.from(now.plusSeconds(600)))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8))).compact();
        assertNull(new TicketingJwtVerifier(secret).verify(token));
    }
}
