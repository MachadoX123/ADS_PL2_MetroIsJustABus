package com.metroisjustabus.ticketing.security;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/** Consults Core's existing authenticated /me contract, including logout revocation. */
public class CoreIdentityClient {

    private final RestClient client;

    public CoreIdentityClient(RestClient client) {
        this.client = client;
    }

    public CoreUser validate(String jwt, String correlationId) {
        try {
            RestClient.RequestHeadersSpec<?> request = client.get()
                    .uri("/api/v1/auth/me")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt);
            if (correlationId != null && correlationId.matches("[A-Za-z0-9._:-]{1,128}")) {
                request = request.header("X-Correlation-ID", correlationId);
            }
            CoreUser user = request.retrieve().body(CoreUser.class);
            if (user == null || user.id() == null || user.role() == null) {
                throw new CoreUnavailableException();
            }
            return user;
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 401) {
                throw new CoreInvalidTokenException();
            }
            throw new CoreUnavailableException();
        } catch (RestClientException e) {
            throw new CoreUnavailableException();
        }
    }

    /** The Core /me response also contains non-security fields, which are ignored. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CoreUser(UUID id, String role) { }

    public static final class CoreInvalidTokenException extends RuntimeException { }

    public static final class CoreUnavailableException extends RuntimeException { }
}
