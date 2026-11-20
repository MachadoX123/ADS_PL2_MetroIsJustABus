package com.metroisjustabus.ticketing;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.metroisjustabus.ticketing.security.CoreIdentityClient;
import com.metroisjustabus.ticketing.security.TicketingPrincipal;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** TASK-TKP-05: real SecurityFilterChain + signed JWT + controlled Core boundary. */
@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TicketingAuthorizationIntegrationTest.AuthProbeController.class)
@TestPropertySource(properties = "jwt.secret=0123456789abcdef0123456789abcdef")
class TicketingAuthorizationIntegrationTest {

    private static final String SECRET = "0123456789abcdef0123456789abcdef";
    private static final String PURCHASES = "/api/v1/ticketing/purchases";
    private static final String PROBE = "/api/v1/ticketing/tickets/__tkp05_probe";

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("ticketing_db").withUsername("mjb").withPassword("mjb_test_password");

    @DynamicPropertySource
    static void postgres(DynamicPropertyRegistry registry) {
        registry.add("DB_HOST", POSTGRES::getHost);
        registry.add("DB_PORT", () -> String.valueOf(POSTGRES.getMappedPort(5432)));
        registry.add("DB_NAME", POSTGRES::getDatabaseName);
        registry.add("DB_USER", POSTGRES::getUsername);
        registry.add("DB_PASSWORD", POSTGRES::getPassword);
    }

    @Autowired MockMvc mvc;
    @MockBean CoreIdentityClient core;

    @Test
    void health_Anonymous_RemainsPublic() throws Exception {
        mvc.perform(get("/api/v1/ticketing/health"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ok"));
        verify(core, never()).validate(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.nullable(String.class));
    }

    @Test
    void purchase_MissingToken_Rejects401BeforeController() throws Exception {
        mvc.perform(post(PURCHASES)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
        verify(core, never()).validate(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.nullable(String.class));
    }

    @Test
    void purchase_MalformedToken_Rejects401WithoutCallingCore() throws Exception {
        mvc.perform(post(PURCHASES).header(HttpHeaders.AUTHORIZATION, "Bearer not.a.jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("INVALID_TOKEN"));
        verify(core, never()).validate(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.nullable(String.class));
    }

    @Test
    void purchase_WrongSignature_Rejects401WithoutCallingCore() throws Exception {
        String token = token(UUID.randomUUID(), "passenger", 3600,
                "different-different-different-secret-key");
        mvc.perform(post(PURCHASES).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized());
        verify(core, never()).validate(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.nullable(String.class));
    }

    @Test
    void purchase_ExpiredToken_Rejects401WithoutCallingCore() throws Exception {
        String token = token(UUID.randomUUID(), "passenger", -60, SECRET);
        mvc.perform(post(PURCHASES).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized());
        verify(core, never()).validate(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.nullable(String.class));
    }

    @Test
    void purchase_ValidStaffRole_Rejects403() throws Exception {
        UUID id = UUID.randomUUID();
        String token = token(id, "staff", 3600, SECRET);
        when(core.validate(eq(token), isNull())).thenReturn(new CoreIdentityClient.CoreUser(id, "staff"));
        mvc.perform(post(PURCHASES).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        verify(core).validate(token, null);
    }

    @Test
    void tickets_ValidPassenger_UsesCoreVerifiedPrincipal() throws Exception {
        UUID id = UUID.randomUUID();
        String token = token(id, "passenger", 3600, SECRET);
        when(core.validate(eq(token), eq("corr-05")))
                .thenReturn(new CoreIdentityClient.CoreUser(id, "passenger"));
        mvc.perform(get(PROBE).header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .header("X-Correlation-ID", "corr-05"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.role").value("passenger"))
                .andExpect(content().string(not(containsString(token))));
        verify(core).validate(token, "corr-05");
    }

    @Test
    void tickets_TokenRevokedByCore_Rejects401() throws Exception {
        String token = token(UUID.randomUUID(), "passenger", 3600, SECRET);
        when(core.validate(eq(token), isNull()))
                .thenThrow(new CoreIdentityClient.CoreInvalidTokenException());
        mvc.perform(get(PROBE).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("INVALID_TOKEN"));
    }

    @Test
    void tickets_CoreUnavailable_Rejects503WithoutGrantingAccess() throws Exception {
        String token = token(UUID.randomUUID(), "passenger", 3600, SECRET);
        when(core.validate(eq(token), isNull()))
                .thenThrow(new CoreIdentityClient.CoreUnavailableException());
        mvc.perform(get(PROBE).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error.code").value("AUTH_SERVICE_UNAVAILABLE"));
    }

    @Test
    void tickets_CoreIdentityMismatch_Rejects401() throws Exception {
        String token = token(UUID.randomUUID(), "passenger", 3600, SECRET);
        when(core.validate(eq(token), isNull()))
                .thenReturn(new CoreIdentityClient.CoreUser(UUID.randomUUID(), "passenger"));
        mvc.perform(get(PROBE).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    private static String token(UUID id, String role, long secondsUntilExpiry, String secret) {
        Instant now = Instant.now();
        SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder().subject(id.toString()).claim("role", role).claim("ver", 0)
                .issuedAt(Date.from(now.minusSeconds(120)))
                .expiration(Date.from(now.plusSeconds(secondsUntilExpiry)))
                .signWith(key).compact();
    }

    /** Test-only endpoint: production does not expose an authentication probe. */
    @RestController
    static class AuthProbeController {
        @GetMapping(PROBE)
        Map<String, String> whoAmI(@AuthenticationPrincipal TicketingPrincipal user) {
            return Map.of("id", user.userId().toString(), "role", user.role());
        }
    }
}
