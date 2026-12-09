package com.metroisjustabus.core.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.metroisjustabus.core.domain.*;
import com.metroisjustabus.core.dto.CreateDisruptionRequestDto;
import com.metroisjustabus.core.dto.DisruptionHistoryEntryDto;
import com.metroisjustabus.core.dto.DisruptionResponseDto;
import com.metroisjustabus.core.security.JwtTokenProvider;
import com.metroisjustabus.core.service.DisruptionService;
import com.metroisjustabus.core.domain.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Spring MVC slice test for DisruptionController.
 * Test names follow Method_Scenario_ExpectedResult pattern.
 *
 * Traceability: RF-007, RF-009, RF-011, RF-013, RF-051
 */
@WebMvcTest(DisruptionController.class)
@AutoConfigureMockMvc(addFilters = false)
class DisruptionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private DisruptionService disruptionService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private UserRepository userRepository;

    private DisruptionResponseDto sampleDisruption() {
        return new DisruptionResponseDto(
                UUID.randomUUID(), DisruptionType.DELAY, "Heavy traffic",
                DisruptionScope.LINE, UUID.randomUUID(), "Red Line",
                null, null, null, null,
                null, null, DisruptionStatus.ACTIVE, null,
                UUID.randomUUID(), Instant.now(), Instant.now());
    }

    @Test
    @DisplayName("GET /api/v1/disruptions?status=ACTIVE returns 200 OK with active disruptions")
    void getActiveList_returns200WithActiveOnly() throws Exception {
        when(disruptionService.listDisruptions(DisruptionStatus.ACTIVE))
                .thenReturn(List.of(sampleDisruption()));

        mockMvc.perform(get("/api/v1/disruptions").param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$[0].type").value("DELAY"));
    }

    @Test
    @DisplayName("GET /api/v1/disruptions returns 200 OK with all disruptions")
    void getAllList_returns200WithAll() throws Exception {
        when(disruptionService.listDisruptions(null))
                .thenReturn(List.of(sampleDisruption()));

        mockMvc.perform(get("/api/v1/disruptions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    @DisplayName("GET /api/v1/disruptions/{id} returns 200 OK for existing disruption")
    void getDisruption_returns200Ok() throws Exception {
        UUID id = UUID.randomUUID();
        when(disruptionService.getDisruption(id)).thenReturn(sampleDisruption());

        mockMvc.perform(get("/api/v1/disruptions/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").exists());
    }

    @Test
    @DisplayName("POST /api/v1/disruptions as staff returns 201 Created")
    @WithMockUser(roles = "STAFF")
    void postAsStaff_returns201() throws Exception {
        CreateDisruptionRequestDto dto = new CreateDisruptionRequestDto(
                DisruptionType.DELAY, "Heavy traffic", DisruptionScope.LINE,
                UUID.randomUUID(), null, null, null, null);

        when(disruptionService.createDisruption(any(), any())).thenReturn(sampleDisruption());

        mockMvc.perform(post("/api/v1/disruptions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto))
                        .principal(() -> "staff"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("POST /api/v1/disruptions/{id}/resolve as staff returns 200 OK with RESOLVED")
    @WithMockUser(roles = "STAFF")
    void resolveAsStaff_returns200Resolved() throws Exception {
        UUID id = UUID.randomUUID();
        DisruptionResponseDto resolved = new DisruptionResponseDto(
                id, DisruptionType.DELAY, "msg", DisruptionScope.LINE,
                UUID.randomUUID(), null, null, null, null, null,
                null, null, DisruptionStatus.RESOLVED, Instant.now(),
                UUID.randomUUID(), Instant.now(), Instant.now());
        when(disruptionService.resolveDisruption(id)).thenReturn(resolved);

        mockMvc.perform(post("/api/v1/disruptions/" + id + "/resolve"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"));
    }

    @Test
    @DisplayName("PATCH /api/v1/disruptions/{id} as staff returns 200 OK")
    @WithMockUser(roles = "STAFF")
    void patchAsStaff_returns200() throws Exception {
        UUID id = UUID.randomUUID();
        when(disruptionService.updateDisruption(eq(id), any())).thenReturn(sampleDisruption());

        mockMvc.perform(patch("/api/v1/disruptions/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Updated message\"}"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /api/v1/disruptions/{id}/history as staff returns 200 OK with revisions")
    @WithMockUser(roles = "STAFF")
    void getHistoryAsStaff_existingDisruption_returns200WithRevisions() throws Exception {
        UUID id = UUID.randomUUID();
        DisruptionHistoryEntryDto entry = new DisruptionHistoryEntryDto(
                UUID.randomUUID(), id, 1, DisruptionHistoryEventType.CREATED,
                DisruptionType.DELAY, "Initial delay", DisruptionScope.LINE,
                UUID.randomUUID(), "Red Line", null, null, null,
                null, null, DisruptionStatus.ACTIVE, null,
                UUID.randomUUID(), Instant.now());
        when(disruptionService.getDisruptionHistory(id)).thenReturn(List.of(entry));

        mockMvc.perform(get("/api/v1/disruptions/" + id + "/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].version").value(1))
                .andExpect(jsonPath("$[0].eventType").value("CREATED"))
                .andExpect(jsonPath("$[0].message").value("Initial delay"));
    }
}
