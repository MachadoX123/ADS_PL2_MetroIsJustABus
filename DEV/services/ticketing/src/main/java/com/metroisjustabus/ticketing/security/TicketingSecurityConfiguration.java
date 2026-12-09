package com.metroisjustabus.ticketing.security;

import com.metroisjustabus.ticketing.validation.api.TicketValidationController;
import com.metroisjustabus.ticketing.validation.reporting.ValidationActivityController;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.client.RestClient;

@Configuration
@EnableWebSecurity
public class TicketingSecurityConfiguration {

    @Bean
    RestClient coreRestClient(
            @Value("${ticketing.auth.core-base-url}") String baseUrl,
            @Value("${ticketing.auth.connect-timeout-ms:1000}") int connectTimeoutMs,
            @Value("${ticketing.auth.read-timeout-ms:2000}") int readTimeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeoutMs);
        factory.setReadTimeout(readTimeoutMs);
        return RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    @Bean
    CoreIdentityClient coreIdentityClient(@Qualifier("coreRestClient") RestClient client) {
        return new CoreIdentityClient(client);
    }

    @Bean
    SecurityFilterChain ticketingFilterChain(HttpSecurity http,
            TicketingJwtVerifier jwtVerifier, CoreIdentityClient coreIdentityClient) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable)
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(errors -> errors
                .authenticationEntryPoint((request, response, e) ->
                        jsonError(response, 401, "UNAUTHORIZED", "Authentication is required"))
                .accessDeniedHandler((request, response, e) ->
                        jsonError(response, 403, "FORBIDDEN", "Insufficient permissions")))
            .authorizeHttpRequests(routes -> routes
                .requestMatchers(HttpMethod.GET, "/api/v1/ticketing/health").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/ticketing/ticket-types",
                        "/api/v1/ticketing/ticket-types/**").permitAll()
                .requestMatchers("/error").permitAll()
                .requestMatchers(HttpMethod.POST, TicketValidationController.PATH).hasRole("STAFF")
                .requestMatchers(HttpMethod.GET, TicketValidationController.PATH).hasRole("STAFF")
                .requestMatchers(HttpMethod.GET, ValidationActivityController.PATH).hasRole("STAFF")
                .requestMatchers("/api/v1/ticketing/purchases", "/api/v1/ticketing/purchases/**",
                        "/api/v1/ticketing/tickets", "/api/v1/ticketing/tickets/**").hasRole("PASSENGER")
                .requestMatchers("/api/v1/ticketing/staff/ticket-types",
                        "/api/v1/ticketing/staff/ticket-types/*").hasRole("STAFF")
                .requestMatchers("/api/v1/ticketing/ticket-types", "/api/v1/ticketing/ticket-types/**")
                    .hasRole("STAFF")
                .anyRequest().denyAll())
            .addFilterBefore(new TicketingAuthenticationFilter(jwtVerifier, coreIdentityClient),
                    UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    static void jsonError(HttpServletResponse response, int status, String code, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");
        response.getWriter().write("{\"error\":{\"code\":\"" + code
                + "\",\"message\":\"" + message + "\"}}");
    }
}
