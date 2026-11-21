package com.metroisjustabus.core.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.metroisjustabus.core.domain.UserRepository;
import com.metroisjustabus.core.dto.LineDto;
import com.metroisjustabus.core.exception.ResourceNotFoundException;
import com.metroisjustabus.core.security.JwtTokenProvider;

import com.metroisjustabus.core.service.LineService;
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
 * Spring MVC slice test for LineController.
 * 
 * Traceability:
 * - RF-001: Consult all bus lines
 * - RF-001, RF-003: Consult specific line details with ordered stops
 * - RF-012: Unauthenticated access
 */
@WebMvcTest(LineController.class)
@AutoConfigureMockMvc(addFilters = false)
class LineControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private LineService lineService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private UserRepository userRepository;

    @Test
    @DisplayName("GET /api/v1/lines returns HTTP 200 OK with list of lines (RF-001, RF-012)")
    void getAllLines_returns200OkWithLines() throws Exception {
        UUID lineId1 = UUID.randomUUID();
        UUID lineId2 = UUID.randomUUID();
        
        LineDto line1 = new LineDto(
            lineId1,
            "Line 1",
            "Description 1",
            true,
            List.of(),
            Instant.now(),
            Instant.now()
        );
        
        LineDto line2 = new LineDto(
            lineId2,
            "Line 2",
            "Description 2",
            true,
            List.of(),
            Instant.now(),
            Instant.now()
        );
        
        when(lineService.getAllLines()).thenReturn(List.of(line1, line2));
        
        mockMvc.perform(get("/api/v1/lines")
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].id").value(lineId1.toString()))
            .andExpect(jsonPath("$[0].name").value("Line 1"))
            .andExpect(jsonPath("$[1].id").value(lineId2.toString()))
            .andExpect(jsonPath("$[1].name").value("Line 2"));
    }

    @Test
    @DisplayName("GET /api/v1/lines/{id} returns HTTP 200 OK with line details (RF-001, RF-003)")
    void getLineById_returns200OkWithLineDetails() throws Exception {
        UUID lineId = UUID.randomUUID();
        Instant now = Instant.now();
        
        LineDto line = new LineDto(
            lineId,
            "Test Line",
            "Test Description",
            true,
            List.of(),
            now,
            now
        );
        
        when(lineService.getLineById(lineId)).thenReturn(line);
        
        mockMvc.perform(get("/api/v1/lines/{id}", lineId)
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.id").value(lineId.toString()))
            .andExpect(jsonPath("$.name").value("Test Line"))
            .andExpect(jsonPath("$.description").value("Test Description"))
            .andExpect(jsonPath("$.isActive").value(true));
    }

    @Test
    @DisplayName("GET /api/v1/lines/{id}/summary returns HTTP 200 OK with line summary (RF-001)")
    void getLineByIdSummary_returns200OkWithLineSummary() throws Exception {
        UUID lineId = UUID.randomUUID();
        Instant now = Instant.now();
        
        LineDto line = new LineDto(
            lineId,
            "Test Line",
            "Test Description",
            true,
            List.of(),
            now,
            now
        );
        
        when(lineService.getLineByIdSummary(lineId)).thenReturn(line);
        
        mockMvc.perform(get("/api/v1/lines/{id}/summary", lineId)
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.id").value(lineId.toString()))
            .andExpect(jsonPath("$.name").value("Test Line"));
    }

    @Test
    @DisplayName("GET /api/v1/lines/search returns HTTP 200 OK with filtered lines (RF-001)")
    void searchLinesByName_returns200OkWithFilteredLines() throws Exception {
        UUID lineId = UUID.randomUUID();
        Instant now = Instant.now();
        
        LineDto line = new LineDto(
            lineId,
            "Downtown Line",
            "Test",
            true,
            List.of(),
            now,
            now
        );
        
        when(lineService.searchLinesByName("Downtown")).thenReturn(List.of(line));
        
        mockMvc.perform(get("/api/v1/lines/search")
                .param("name", "Downtown")
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].name").value("Downtown Line"));
    }

    @Test
    @DisplayName("GET /api/v1/lines returns HTTP 404 NOT_FOUND when line not found (RF-001)")
    void getLineById_returns404WhenNotFound() throws Exception {
        UUID lineId = UUID.randomUUID();
        
        when(lineService.getLineById(lineId)).thenThrow(
            new ResourceNotFoundException("LINE_NOT_FOUND", "Line with id " + lineId + " not found"));

        mockMvc.perform(get("/api/v1/lines/{id}", lineId)
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.error.code").value("LINE_NOT_FOUND"));
    }
}
