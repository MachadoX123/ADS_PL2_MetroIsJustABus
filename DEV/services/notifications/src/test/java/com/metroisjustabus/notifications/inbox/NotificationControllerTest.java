package com.metroisjustabus.notifications.inbox;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.metroisjustabus.notifications.coreclient.CoreClient;
import com.metroisjustabus.notifications.security.NotificationsJwtVerifier;
import com.metroisjustabus.notifications.security.SecurityConfig;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Spring MVC slice tests for NotificationController (task 5.1).
 * Test names follow Method_Scenario_ExpectedResult pattern. Traceability: RF-046.
 */
@WebMvcTest(NotificationController.class)
@Import(SecurityConfig.class)
class NotificationControllerTest {

    private static final String TOKEN = "good-token";
    private static final String STAFF_TOKEN = "staff-token";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private NotificationService notificationService;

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

    private NotificationResponse sample(UUID id, Instant readAt) {
        return new NotificationResponse(
                id, UUID.randomUUID(), "DISRUPTION_CREATED", "IN_APP",
                "New disruption", "Line 1 has a disruption", readAt, Instant.now());
    }

    @Test
    @DisplayName("GET /api/v1/notifications returns only the caller's notifications (RF-046)")
    void listNotifications_ReturnsOwnOnly() throws Exception {
        when(notificationService.listNotifications(passengerId, false))
                .thenReturn(List.of(sample(UUID.randomUUID(), null)));

        mockMvc.perform(get("/api/v1/notifications").header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("New disruption"))
                .andExpect(jsonPath("$[0].readAt").doesNotExist());
    }

    @Test
    @DisplayName("GET /api/v1/notifications?unread=true returns only unread notifications (RF-046)")
    void filterUnread_ReturnsOnlyUnread() throws Exception {
        when(notificationService.listNotifications(passengerId, true))
                .thenReturn(List.of(sample(UUID.randomUUID(), null)));

        mockMvc.perform(get("/api/v1/notifications")
                        .param("unread", "true")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].readAt").doesNotExist());
    }

    @Test
    @DisplayName("POST /api/v1/notifications/{id}/read sets readAt (RF-046)")
    void markAsRead_SetsReadAt() throws Exception {
        UUID notificationId = UUID.randomUUID();
        Instant readAt = Instant.now();
        when(notificationService.markAsRead(passengerId, notificationId))
                .thenReturn(sample(notificationId, readAt));

        mockMvc.perform(post("/api/v1/notifications/{id}/read", notificationId)
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(notificationId.toString()))
                .andExpect(jsonPath("$.readAt").exists());
    }

    @Test
    @DisplayName("GET /api/v1/notifications without token returns 401 (RF-046)")
    void unauthenticated_Returns401() throws Exception {
        mockMvc.perform(get("/api/v1/notifications"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("STAFF token is forbidden on all notification endpoints (403, RNF-009)")
    void staffRole_Returns403() throws Exception {
        UUID staffId = UUID.randomUUID();
        when(jwtVerifier.verify(STAFF_TOKEN))
                .thenReturn(new NotificationsJwtVerifier.VerifiedClaims(staffId, "staff", 0));
        when(coreClient.resolveTokenVersion(staffId)).thenReturn(0);

        mockMvc.perform(get("/api/v1/notifications").header("Authorization", "Bearer " + STAFF_TOKEN))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        mockMvc.perform(post("/api/v1/notifications/{id}/read", UUID.randomUUID())
                        .header("Authorization", "Bearer " + STAFF_TOKEN))
                .andExpect(status().isForbidden());
    }
}
