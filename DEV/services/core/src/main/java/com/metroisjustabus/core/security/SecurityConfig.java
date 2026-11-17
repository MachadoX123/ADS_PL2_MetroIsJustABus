package com.metroisjustabus.core.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Spring Security Configuration for Core Service.
 * Configures BCryptPasswordEncoder (work factor 12 per REQ-ACC-05 / design.md)
 * and sets up stateless session management with public routes for registration.
 *
 * Traceability: REQ-ACC-01, REQ-ACC-05, RNF-009, TASK-ACC-03
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        // Enforce BCrypt cost factor 12 (REQ-ACC-05, design.md §2.4 & §5)
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // Allow unauthenticated registration and login (REQ-ACC-01, RF-057, TASK-AUTH-03)
                .requestMatchers(HttpMethod.POST, "/api/v1/auth/register", "/api/v1/auth/login").permitAll()
                // Allow unauthenticated public endpoints
                .requestMatchers("/api/v1/core/health", "/api/v1/core/health/**", "/api/v1/lines/**", "/api/v1/schedules/**").permitAll()
                // All other requests require valid JWT authentication
                .anyRequest().authenticated()
            );

        return http.build();
    }
}
