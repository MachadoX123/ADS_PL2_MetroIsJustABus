package com.metroisjustabus.ticketing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServiceUnavailable;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withUnauthorizedRequest;

import com.metroisjustabus.ticketing.security.CoreIdentityClient;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** Tests the exact outbound Core /me contract without changing Core or starting HTTP servers. */
class CoreIdentityClientHttpTest {

    @Test
    void core200_ReturnsUserAndForwardsBearerAndCorrelation() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://core:8080");
        MockRestServiceServer mock = MockRestServiceServer.bindTo(builder).build();
        UUID id = UUID.randomUUID();
        mock.expect(requestTo("http://core:8080/api/v1/auth/me"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer signed-jwt"))
                .andExpect(header("X-Correlation-ID", "test-correlation"))
                .andRespond(withSuccess("{\"id\":\"" + id
                        + "\",\"role\":\"passenger\",\"email\":\"test@example.com\"}",
                        MediaType.APPLICATION_JSON));

        CoreIdentityClient.CoreUser user = new CoreIdentityClient(builder.build())
                .validate("signed-jwt", "test-correlation");
        assertEquals(id, user.id());
        assertEquals("passenger", user.role());
        mock.verify();
    }

    @Test
    void core401_RejectsRevokedOrExpiredToken() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://core:8080");
        MockRestServiceServer mock = MockRestServiceServer.bindTo(builder).build();
        mock.expect(requestTo("http://core:8080/api/v1/auth/me"))
                .andRespond(withUnauthorizedRequest());
        assertThrows(CoreIdentityClient.CoreInvalidTokenException.class,
                () -> new CoreIdentityClient(builder.build()).validate("revoked", null));
        mock.verify();
    }

    @Test
    void core503_IsNotTreatedAsAuthenticated() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://core:8080");
        MockRestServiceServer mock = MockRestServiceServer.bindTo(builder).build();
        mock.expect(requestTo("http://core:8080/api/v1/auth/me"))
                .andRespond(withServiceUnavailable());
        assertThrows(CoreIdentityClient.CoreUnavailableException.class,
                () -> new CoreIdentityClient(builder.build()).validate("signed-jwt", null));
        mock.verify();
    }
}
