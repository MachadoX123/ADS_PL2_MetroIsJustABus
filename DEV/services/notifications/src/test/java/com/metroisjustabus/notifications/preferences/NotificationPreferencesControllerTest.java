package com.metroisjustabus.notifications.preferences;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.metroisjustabus.notifications.coreclient.CoreClient;
import com.metroisjustabus.notifications.security.NotificationsJwtVerifier;
import com.metroisjustabus.notifications.security.SecurityConfig;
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
 * Spring MVC slice tests for NotificationPreferencesController (task 3.1).
 * Test names follow Method_Scenario_ExpectedResult pattern. Traceability: RF-041.
 */
@WebMvcTest(NotificationPreferencesController.class)
@Import(SecurityConfig.class)
class NotificationPreferencesControllerTest {

    private static final String TOKEN = "good-token";
    private static final String STAFF_TOKEN = "staff-token";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private NotificationPreferenceService preferenceService;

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

    @Test
    @DisplayName("GET /api/v1/notifications/preferences returns 200 with the passenger's preferences (RF-041)")
    void getPreferences_Returns200() throws Exception {
        when(preferenceService.getPreferences(passengerId))
                .thenReturn(new NotificationPreferencesResponse(
                        passengerId, List.of("IN_APP"), List.of("DISRUPTION_CREATED")));

        mockMvc.perform(get("/api/v1/notifications/preferences").header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.passengerId").value(passengerId.toString()))
                .andExpect(jsonPath("$.channels[0]").value("IN_APP"));
    }

    @Test
    @DisplayName("PUT /api/v1/notifications/preferences persists channels and event types (RF-041)")
    void updatePreferences_Returns200AndPersists() throws Exception {
        var request = new UpdatePreferencesRequest(List.of("IN_APP", "EMAIL"), List.of("SCHEDULE_CHANGED"));
        when(preferenceService.updatePreferences(eq(passengerId), any(UpdatePreferencesRequest.class)))
                .thenReturn(new NotificationPreferencesResponse(
                        passengerId, request.channels(), request.eventTypes()));

        mockMvc.perform(put("/api/v1/notifications/preferences")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.channels[1]").value("EMAIL"))
                .andExpect(jsonPath("$.eventTypes[0]").value("SCHEDULE_CHANGED"));
    }

    @Test
    @DisplayName("PUT /api/v1/notifications/preferences without token returns 401 (RF-041)")
    void unauthenticated_Returns401() throws Exception {
        var request = new UpdatePreferencesRequest(List.of("IN_APP"), List.of("DISRUPTION_CREATED"));
        mockMvc.perform(put("/api/v1/notifications/preferences")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("STAFF token is forbidden on all preferences endpoints (403, RNF-009)")
    void staffRole_Returns403() throws Exception {
        UUID staffId = UUID.randomUUID();
        when(jwtVerifier.verify(STAFF_TOKEN))
                .thenReturn(new NotificationsJwtVerifier.VerifiedClaims(staffId, "staff", 0));
        when(coreClient.resolveTokenVersion(staffId)).thenReturn(0);

        mockMvc.perform(get("/api/v1/notifications/preferences").header("Authorization", "Bearer " + STAFF_TOKEN))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        var request = new UpdatePreferencesRequest(List.of("IN_APP"), List.of("DISRUPTION_CREATED"));
        mockMvc.perform(put("/api/v1/notifications/preferences")
                        .header("Authorization", "Bearer " + STAFF_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }
}
