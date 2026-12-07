package com.metroisjustabus.notifications.subscription;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.metroisjustabus.notifications.coreclient.CoreClient;
import com.metroisjustabus.notifications.exception.InvalidTargetException;
import com.metroisjustabus.notifications.exception.ResourceNotFoundException;
import com.metroisjustabus.notifications.exception.SubscriptionAlreadyExistsException;
import com.metroisjustabus.notifications.security.NotificationsJwtVerifier;
import com.metroisjustabus.notifications.security.SecurityConfig;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Spring MVC slice tests for SubscriptionController (task 2.2).
 * Security chain is active: 401 without a token, ver-claim revocation via CoreClient.
 * Test names follow Method_Scenario_ExpectedResult pattern. Traceability: RF-038, RF-039, RF-040.
 */
@WebMvcTest(SubscriptionController.class)
@Import(SecurityConfig.class)
class SubscriptionControllerTest {

    private static final String TOKEN = "good-token";
    private static final String STAFF_TOKEN = "staff-token";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private SubscriptionService subscriptionService;

    @MockBean
    private NotificationsJwtVerifier jwtVerifier;

    @MockBean
    private CoreClient coreClient;

    private UUID passengerId;

    @BeforeEach
    void setUp() {
        passengerId = UUID.randomUUID();
        when(jwtVerifier.verify(TOKEN))
                .thenReturn(new NotificationsJwtVerifier.VerifiedClaims(passengerId, "passenger", 0));
        when(coreClient.resolveTokenVersion(passengerId)).thenReturn(0);
    }

    private SubscriptionResponse sampleResponse(UUID targetId) {
        return new SubscriptionResponse(
                UUID.randomUUID(), passengerId, TargetType.LINE, targetId, null, true, Instant.now());
    }

    @Test
    @DisplayName("POST /api/v1/subscriptions returns 201 Created (RF-038)")
    void createSubscription_Returns201() throws Exception {
        UUID targetId = UUID.randomUUID();
        when(subscriptionService.createSubscription(eq(passengerId), any(CreateSubscriptionRequest.class)))
                .thenReturn(sampleResponse(targetId));

        var body = new CreateSubscriptionRequest(TargetType.LINE, targetId, null);
        mockMvc.perform(post("/api/v1/subscriptions")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.targetType").value("LINE"))
                .andExpect(jsonPath("$.targetId").value(targetId.toString()))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    @DisplayName("POST /api/v1/subscriptions without token returns 401")
    void unauthenticated_Returns401() throws Exception {
        var body = new CreateSubscriptionRequest(TargetType.LINE, UUID.randomUUID(), null);
        mockMvc.perform(post("/api/v1/subscriptions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("POST /api/v1/subscriptions with revoked token (ver mismatch) returns 401 (RF-058)")
    void revokedToken_Returns401() throws Exception {
        when(coreClient.resolveTokenVersion(passengerId)).thenReturn(1);

        var body = new CreateSubscriptionRequest(TargetType.LINE, UUID.randomUUID(), null);
        mockMvc.perform(post("/api/v1/subscriptions")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("INVALID_TOKEN"));
    }

    @Test
    @DisplayName("POST /api/v1/subscriptions for an already-subscribed target returns 409 (RF-039)")
    void duplicate_Returns409() throws Exception {
        when(subscriptionService.createSubscription(eq(passengerId), any(CreateSubscriptionRequest.class)))
                .thenThrow(new SubscriptionAlreadyExistsException("You are already subscribed to this target."));

        var body = new CreateSubscriptionRequest(TargetType.LINE, UUID.randomUUID(), null);
        mockMvc.perform(post("/api/v1/subscriptions")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("SUBSCRIPTION_ALREADY_EXISTS"));
    }

    @Test
    @DisplayName("POST /api/v1/subscriptions for a non-existent target returns 422 INVALID_TARGET (RF-038)")
    void invalidTarget_Returns422() throws Exception {
        when(subscriptionService.createSubscription(eq(passengerId), any(CreateSubscriptionRequest.class)))
                .thenThrow(new InvalidTargetException("Target LINE does not exist."));

        var body = new CreateSubscriptionRequest(TargetType.LINE, UUID.randomUUID(), LocalDate.now());
        mockMvc.perform(post("/api/v1/subscriptions")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("INVALID_TARGET"));
    }

    @Test
    @DisplayName("GET /api/v1/subscriptions returns only the caller's subscriptions (RF-040)")
    void listSubscriptions_ReturnsOwn() throws Exception {
        when(subscriptionService.listSubscriptions(passengerId)).thenReturn(List.of(sampleResponse(UUID.randomUUID())));

        mockMvc.perform(get("/api/v1/subscriptions").header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].passengerId").value(passengerId.toString()));
    }

    @Test
    @DisplayName("DELETE /api/v1/subscriptions/{id} returns 204 on success (RF-040)")
    void cancelSubscription_Returns204() throws Exception {
        UUID subId = UUID.randomUUID();
        mockMvc.perform(delete("/api/v1/subscriptions/{id}", subId).header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("DELETE /api/v1/subscriptions/{id} for another passenger's subscription returns 404 (RF-040)")
    void cancelOtherPassengerSubscription_Returns404() throws Exception {
        UUID subId = UUID.randomUUID();
        doThrow(new ResourceNotFoundException("SUBSCRIPTION_NOT_FOUND", "Subscription not found."))
                .when(subscriptionService).cancelSubscription(passengerId, subId);

        mockMvc.perform(delete("/api/v1/subscriptions/{id}", subId).header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("SUBSCRIPTION_NOT_FOUND"));
    }

    @Test
    @DisplayName("STAFF token is forbidden on all subscription endpoints (403, RNF-009)")
    void staffRole_Returns403() throws Exception {
        UUID staffId = UUID.randomUUID();
        when(jwtVerifier.verify(STAFF_TOKEN))
                .thenReturn(new NotificationsJwtVerifier.VerifiedClaims(staffId, "staff", 0));
        when(coreClient.resolveTokenVersion(staffId)).thenReturn(0);

        var body = new CreateSubscriptionRequest(TargetType.LINE, UUID.randomUUID(), null);
        mockMvc.perform(post("/api/v1/subscriptions")
                        .header("Authorization", "Bearer " + STAFF_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        mockMvc.perform(get("/api/v1/subscriptions").header("Authorization", "Bearer " + STAFF_TOKEN))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/subscriptions/{id}", UUID.randomUUID())
                        .header("Authorization", "Bearer " + STAFF_TOKEN))
                .andExpect(status().isForbidden());
    }
}
