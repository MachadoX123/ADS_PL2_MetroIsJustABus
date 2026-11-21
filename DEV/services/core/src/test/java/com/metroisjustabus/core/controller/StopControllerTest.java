package com.metroisjustabus.core.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.metroisjustabus.core.domain.UserRepository;
import com.metroisjustabus.core.dto.StopDto;
import com.metroisjustabus.core.security.JwtTokenProvider;

import com.metroisjustabus.core.service.StopService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Spring MVC slice test for StopController.
 * 
 * Traceability:
 * - RF-002: Consult all stops
 * - RF-002: Consult specific stop details with serving lines
 * - RF-012: Unauthenticated access
 */
@WebMvcTest(StopController.class)
@AutoConfigureMockMvc(addFilters = false)
class StopControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private StopService stopService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private UserRepository userRepository;

    @Test
    @DisplayName("GET /api/v1/stops returns HTTP 200 OK with list of stops (RF-002, RF-012)")
    void getAllStops_returns200OkWithStops() throws Exception {
        UUID stopId = UUID.randomUUID();
        
        StopDto stop = new StopDto(
            stopId,
            "Central Station",
            40.7128,
            -74.0060,
            "Main station",
            List.of(),
            Instant.now(),
            Instant.now()
        );
        
        when(stopService.getAllStops()).thenReturn(List.of(stop));
        
        mockMvc.perform(get("/api/v1/stops")
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].name").value("Central Station"));
    }

    @Test
    @DisplayName("GET /api/v1/stops/{id} returns HTTP 200 OK with stop details (RF-002)")
    void getStopById_returns200OkWithStopDetails() throws Exception {
        UUID stopId = UUID.randomUUID();
        
        StopDto stop = new StopDto(
            stopId,
            "Test Stop",
            0.0,
            0.0,
            "Test",
            List.of(),
            Instant.now(),
            Instant.now()
        );
        
        when(stopService.getStopById(stopId)).thenReturn(stop);
        
        mockMvc.perform(get("/api/v1/stops/{id}", stopId)
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.id").value(stopId.toString()))
            .andExpect(jsonPath("$.name").value("Test Stop"));
    }

    @Test
    @DisplayName("GET /api/v1/stops/by-line/{lineId} returns HTTP 200 OK with stops for line (RF-002)")
    void getStopsByLineId_returns200OkWithStopsForLine() throws Exception {
        UUID lineId = UUID.randomUUID();
        UUID stopId = UUID.randomUUID();
        
        StopDto stop = new StopDto(
            stopId,
            "Test Stop",
            0.0,
            0.0,
            "Test",
            List.of(),
            Instant.now(),
            Instant.now()
        );
        
        when(stopService.getStopsByLineId(lineId)).thenReturn(List.of(stop));
        
        mockMvc.perform(get("/api/v1/stops/by-line/{lineId}", lineId)
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    @DisplayName("GET /api/v1/stops/{stopId}/lines returns HTTP 200 OK with line IDs (RF-002)")
    void getLineIdsByStopId_returns200OkWithLineIds() throws Exception {
        UUID stopId = UUID.randomUUID();
        UUID lineId1 = UUID.randomUUID();
        UUID lineId2 = UUID.randomUUID();
        
        when(stopService.getLineIdsByStopId(stopId)).thenReturn(List.of(lineId1, lineId2));
        
        mockMvc.perform(get("/api/v1/stops/{stopId}/lines", stopId)
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    @DisplayName("GET /api/v1/stops/search returns HTTP 200 OK with filtered stops (RF-002)")
    void searchStopsByName_returns200OkWithFilteredStops() throws Exception {
        UUID stopId = UUID.randomUUID();
        
        StopDto stop = new StopDto(
            stopId,
            "Central Station",
            0.0,
            0.0,
            "Test",
            List.of(),
            Instant.now(),
            Instant.now()
        );
        
        when(stopService.searchStopsByName("Central")).thenReturn(List.of(stop));
        
        mockMvc.perform(get("/api/v1/stops/search")
                .param("name", "Central")
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.length()").value(1));
    }
}
