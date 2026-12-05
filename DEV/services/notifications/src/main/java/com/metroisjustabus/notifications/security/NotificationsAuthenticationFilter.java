package com.metroisjustabus.notifications.security;

import com.metroisjustabus.notifications.coreclient.CoreClient;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Extracts and verifies the Bearer JWT, then populates SecurityContext
 * with the passenger ID and role from the token claims.
 *
 * The token's ver claim is checked against Core's current token version
 * (RF-058): a token revoked in Core (logout / password change) is rejected
 * here as well. If Core is unreachable the check fails open so the service
 * stays available (RNF-004 failure isolation).
 */
@Component
public class NotificationsAuthenticationFilter extends OncePerRequestFilter {

    private final NotificationsJwtVerifier jwtVerifier;
    private final CoreClient coreClient;

    public NotificationsAuthenticationFilter(NotificationsJwtVerifier jwtVerifier, CoreClient coreClient) {
        this.jwtVerifier = jwtVerifier;
        this.coreClient = coreClient;
    }

    @Override
    protected void doFilterInternal(
        @NonNull HttpServletRequest request,
        @NonNull HttpServletResponse response,
        @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        String authHeader = request.getHeader("Authorization");

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(7).trim();
        NotificationsJwtVerifier.VerifiedClaims claims = jwtVerifier.verify(token);

        if (claims == null) {
            SecurityContextHolder.clearContext();
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write(
                "{\"error\":{\"code\":\"INVALID_TOKEN\",\"message\":\"Token is invalid or expired\"}}");
            return;
        }

        // RF-058: reject tokens revoked in Core (ver mismatch). Fail open if Core is down.
        Integer currentVersion = coreClient.resolveTokenVersion(claims.userId());
        if (currentVersion != null && currentVersion != claims.tokenVersion()) {
            SecurityContextHolder.clearContext();
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write(
                "{\"error\":{\"code\":\"INVALID_TOKEN\",\"message\":\"Token has been revoked\"}}");
            return;
        }

        SimpleGrantedAuthority authority =
            new SimpleGrantedAuthority("ROLE_" + claims.role().toUpperCase());
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
            claims.userId().toString(),
            null,
            List.of(authority)
        );
        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(authentication);

        filterChain.doFilter(request, response);
    }
}
