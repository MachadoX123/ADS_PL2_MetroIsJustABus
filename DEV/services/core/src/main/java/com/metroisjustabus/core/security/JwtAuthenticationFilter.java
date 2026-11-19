package com.metroisjustabus.core.security;

import com.metroisjustabus.core.domain.User;
import com.metroisjustabus.core.domain.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Filter that intercepts incoming HTTP requests, validates Bearer JWT tokens,
 * checks that the token's version matches the user's current database token_version,
 * and populates the SecurityContext with the authenticated user.
 *
 * Traceability: RF-058, RNF-009, AS-31, TASK-AUTH-11
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenProvider jwtTokenProvider;
    private final UserRepository userRepository;

    public JwtAuthenticationFilter(JwtTokenProvider jwtTokenProvider, UserRepository userRepository) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.userRepository = userRepository;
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

        if (!jwtTokenProvider.validateToken(token)) {
            handleInvalidToken(response);
            return;
        }

        try {
            String userIdStr = jwtTokenProvider.getUserIdFromToken(token);
            Integer tokenVersion = jwtTokenProvider.getTokenVersionFromToken(token);

            if (userIdStr == null || tokenVersion == null) {
                handleInvalidToken(response);
                return;
            }

            UUID userId = UUID.fromString(userIdStr);
            Optional<User> userOptional = userRepository.findById(userId);

            if (userOptional.isEmpty()) {
                handleInvalidToken(response);
                return;
            }

            User user = userOptional.get();

            // Verify server-side token version matches current database version (RF-058)
            if (!tokenVersion.equals(user.getTokenVersion())) {
                handleInvalidToken(response);
                return;
            }

            // Valid token and matching version: populate SecurityContext
            String role = user.getRole() != null ? user.getRole() : "passenger";
            SimpleGrantedAuthority authority = new SimpleGrantedAuthority("ROLE_" + role.toUpperCase());
            UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                user,
                null,
                List.of(authority)
            );
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authentication);

            filterChain.doFilter(request, response);
        } catch (Exception e) {
            handleInvalidToken(response);
        }
    }

    private void handleInvalidToken(HttpServletResponse response) throws IOException {
        SecurityContextHolder.clearContext();
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"error\":{\"code\":\"INVALID_TOKEN\",\"message\":\"Token has been revoked or expired\"}}");
    }
}
