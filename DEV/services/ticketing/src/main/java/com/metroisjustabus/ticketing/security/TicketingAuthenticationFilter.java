package com.metroisjustabus.ticketing.security;

import com.metroisjustabus.ticketing.security.CoreIdentityClient.CoreInvalidTokenException;
import com.metroisjustabus.ticketing.security.CoreIdentityClient.CoreUnavailableException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpMethod;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Rejects forged/expired JWTs locally; then asks Core to check current tokenVersion.
 * A failed Core lookup is never treated as successful authentication.
 */
public class TicketingAuthenticationFilter extends OncePerRequestFilter {

    private final TicketingJwtVerifier jwtVerifier;
    private final CoreIdentityClient coreIdentityClient;

    public TicketingAuthenticationFilter(TicketingJwtVerifier jwtVerifier,
            CoreIdentityClient coreIdentityClient) {
        this.jwtVerifier = jwtVerifier;
        this.coreIdentityClient = coreIdentityClient;
    }

    @Override
    protected boolean shouldNotFilter(@NonNull HttpServletRequest request) {
        String path = request.getServletPath();
        if (path.equals("/error")) {
            return true;
        }
        if (!HttpMethod.GET.matches(request.getMethod())) {
            return false;
        }
        return path.equals("/api/v1/ticketing/health")
                || path.equals("/api/v1/ticketing/ticket-types")
                || path.startsWith("/api/v1/ticketing/ticket-types/");
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response, @NonNull FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header == null) {
            chain.doFilter(request, response);
            return;
        }
        if (!header.startsWith("Bearer ") || header.substring(7).isBlank()) {
            TicketingSecurityConfiguration.jsonError(response, 401, "INVALID_TOKEN", "Invalid bearer token");
            return;
        }
        String token = header.substring(7).trim();
        TicketingJwtVerifier.VerifiedClaims verified = jwtVerifier.verify(token);
        if (verified == null) {
            TicketingSecurityConfiguration.jsonError(response, 401, "INVALID_TOKEN", "Invalid bearer token");
            return;
        }
        try {
            CoreIdentityClient.CoreUser current = coreIdentityClient.validate(token,
                    request.getHeader("X-Correlation-ID"));
            // Core is the authority. Do not accept inconsistent identities or roles.
            if (!verified.userId().equals(current.id()) || !verified.role().equals(current.role())) {
                TicketingSecurityConfiguration.jsonError(response, 401, "INVALID_TOKEN", "Invalid bearer token");
                return;
            }
            var principal = new TicketingPrincipal(current.id(), current.role());
            var authentication = new UsernamePasswordAuthenticationToken(principal, null,
                    List.of(new SimpleGrantedAuthority("ROLE_" + current.role().toUpperCase())));
            SecurityContextHolder.getContext().setAuthentication(authentication);
            chain.doFilter(request, response);
        } catch (CoreInvalidTokenException e) {
            TicketingSecurityConfiguration.jsonError(response, 401, "INVALID_TOKEN", "Invalid bearer token");
        } catch (CoreUnavailableException e) {
            TicketingSecurityConfiguration.jsonError(response, 503, "AUTH_SERVICE_UNAVAILABLE",
                    "Authentication service temporarily unavailable");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
