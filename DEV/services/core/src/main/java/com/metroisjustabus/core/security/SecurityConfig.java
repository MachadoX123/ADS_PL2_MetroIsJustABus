package com.metroisjustabus.core.security;

import com.metroisjustabus.core.controller.PlannedTripCapacityController;
import com.metroisjustabus.core.controller.TripOccupancyQueryController;
import com.metroisjustabus.core.controller.TripOccurrenceController;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * Spring Security Configuration for Core Service.
 * Configures BCryptPasswordEncoder (work factor 12 per REQ-ACC-05 / design.md)
 * and sets up stateless session management with JwtAuthenticationFilter and RBAC.
 *
 * Traceability: REQ-ACC-01, REQ-ACC-05, RF-017, RF-057, RF-058, RNF-009, TASK-AUTH-11, TASK-RBAC-02
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        // Enforce BCrypt cost factor 12 (REQ-ACC-05, design.md §2.4 & §5)
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
        HttpSecurity http,
        JwtAuthenticationFilter jwtAuthenticationFilter
    ) throws Exception {
        RequestMatcher staffOperations = new OrRequestMatcher(
                new AntPathRequestMatcher(PlannedTripCapacityController.PATH, HttpMethod.PUT.name()),
                new AntPathRequestMatcher(TripOccupancyQueryController.STAFF_PATH),
                new AntPathRequestMatcher(TripOccurrenceController.PATH, HttpMethod.PUT.name()));
        http
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((request, response, authException) -> {
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    response.setContentType("application/json");
                    response.setCharacterEncoding("UTF-8");
                    response.getWriter().write("{\"error\":{\"code\":\"UNAUTHORIZED\",\"message\":\"Authentication is required to access this resource\"}}");
                })
                .accessDeniedHandler((request, response, accessDeniedException) -> {
                    String message = staffOperations.matches(request)
                            ? "Staff permission is required"
                            : "Insufficient permissions to access this resource";
                    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    response.setContentType("application/json");
                    response.setCharacterEncoding("UTF-8");
                    response.getWriter().write("{\"error\":{\"code\":\"FORBIDDEN\",\"message\":\"" + message + "\"}}");
                })
            )
            .authorizeHttpRequests(auth -> auth
                // Allow unauthenticated registration and login (REQ-ACC-01, RF-057, TASK-AUTH-03)
                .requestMatchers(HttpMethod.POST, "/api/v1/auth/register", "/api/v1/auth/login").permitAll()
                .requestMatchers(staffOperations).hasRole("STAFF")
                // Allow unauthenticated public endpoints (RF-001, RF-002, RF-004, RF-005, RF-006, RF-012, AS-19)
                .requestMatchers("/api/v1/core/health", "/api/v1/core/health/**",
                    "/api/v1/lines", "/api/v1/lines/**",
                    "/api/v1/stops", "/api/v1/stops/**",
                    "/api/v1/schedules", "/api/v1/schedules/**").permitAll()
                // Staff-only immutable disruption revision history (RF-055, RF-017)
                .requestMatchers(HttpMethod.GET, "/api/v1/disruptions/*/history").hasRole("STAFF")
                // Allow unauthenticated GET on disruptions (public read, RF-011, RF-013, AS-19)
                .requestMatchers(HttpMethod.GET, "/api/v1/disruptions", "/api/v1/disruptions/**").permitAll()
                // Internal service-to-service API (secret checked in controller)
                .requestMatchers("/api/v1/internal/**").permitAll()
                // Staff-only write endpoints on disruptions require authentication (role check via @PreAuthorize)
                .requestMatchers(HttpMethod.POST, "/api/v1/disruptions", "/api/v1/disruptions/**").authenticated()
                .requestMatchers(HttpMethod.PATCH, "/api/v1/disruptions/**").authenticated()
                // Staff-only operational endpoints (RF-017, RNF-009, TASK-RBAC-02)
                .requestMatchers("/api/v1/staff", "/api/v1/staff/**").hasRole("STAFF")
                // All other requests require valid JWT authentication (e.g. POST /api/v1/auth/logout)
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
