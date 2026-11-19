package com.metroisjustabus.core.security;

import com.metroisjustabus.core.domain.User;
import com.metroisjustabus.core.domain.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @Mock
    private UserRepository userRepository;

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private FilterChain filterChain;

    @InjectMocks
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Request without Authorization header continues filter chain without setting authentication")
    void doFilter_withoutAuthorizationHeader_continuesChain() throws Exception {
        when(request.getHeader("Authorization")).thenReturn(null);

        jwtAuthenticationFilter.doFilter(request, response, filterChain);

        verify(filterChain).doFilter(request, response);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    @DisplayName("Valid token with matching version populates SecurityContext and continues chain")
    void doFilter_withValidTokenAndMatchingVersion_setsAuthentication() throws Exception {
        UUID userId = UUID.randomUUID();
        User user = new User(userId, "test@example.com", "hash", "Test User", "passenger", 1);

        when(request.getHeader("Authorization")).thenReturn("Bearer valid-jwt");
        when(jwtTokenProvider.validateToken("valid-jwt")).thenReturn(true);
        when(jwtTokenProvider.getUserIdFromToken("valid-jwt")).thenReturn(userId.toString());
        when(jwtTokenProvider.getTokenVersionFromToken("valid-jwt")).thenReturn(1);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        jwtAuthenticationFilter.doFilter(request, response, filterChain);

        verify(filterChain).doFilter(request, response);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication().getPrincipal()).isEqualTo(user);
    }

    @Test
    @DisplayName("Token with stale version returns 401 INVALID_TOKEN")
    void doFilter_withStaleTokenVersion_returns401InvalidToken() throws Exception {
        UUID userId = UUID.randomUUID();
        // User in DB has token_version = 2 (incremented after logout)
        User user = new User(userId, "test@example.com", "hash", "Test User", "passenger", 2);

        when(request.getHeader("Authorization")).thenReturn("Bearer stale-jwt");
        when(jwtTokenProvider.validateToken("stale-jwt")).thenReturn(true);
        when(jwtTokenProvider.getUserIdFromToken("stale-jwt")).thenReturn(userId.toString());
        // Token has older version 1
        when(jwtTokenProvider.getTokenVersionFromToken("stale-jwt")).thenReturn(1);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        StringWriter out = new StringWriter();
        when(response.getWriter()).thenReturn(new PrintWriter(out));

        jwtAuthenticationFilter.doFilter(request, response, filterChain);

        verify(response).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        verify(filterChain, never()).doFilter(request, response);
        assertThat(out.toString()).contains("INVALID_TOKEN");
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    @DisplayName("Invalid token signature returns 401 INVALID_TOKEN")
    void doFilter_withInvalidToken_returns401InvalidToken() throws Exception {
        when(request.getHeader("Authorization")).thenReturn("Bearer bad-jwt");
        when(jwtTokenProvider.validateToken("bad-jwt")).thenReturn(false);

        StringWriter out = new StringWriter();
        when(response.getWriter()).thenReturn(new PrintWriter(out));

        jwtAuthenticationFilter.doFilter(request, response, filterChain);

        verify(response).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        verify(filterChain, never()).doFilter(request, response);
        assertThat(out.toString()).contains("INVALID_TOKEN");
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }
}
