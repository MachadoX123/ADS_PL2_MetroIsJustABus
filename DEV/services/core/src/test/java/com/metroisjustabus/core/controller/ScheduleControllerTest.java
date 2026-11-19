package com.metroisjustabus.core.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.metroisjustabus.core.domain.DayOfWeek;
import com.metroisjustabus.core.domain.OperationalCondition;
import com.metroisjustabus.core.domain.UserRepository;
import com.metroisjustabus.core.dto.ScheduleDto;
import com.metroisjustabus.core.security.JwtTokenProvider;

import com.metroisjustabus.core.service.ScheduleService;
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
 * Spring MVC slice test for ScheduleController.
 * 
 * Traceability:
 * - RF-004, RF-005, RF-006: Consult schedules and planned trips
 * - RF-012: Unauthenticated access
 */
@WebMvcTest(ScheduleController.class)
@AutoConfigureMockMvc(addFilters = false)
class ScheduleControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private ScheduleService scheduleService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private UserRepository userRepository;

    @Test
    @DisplayName("GET /api/v1/lines/{lineId}/schedules returns HTTP 200 OK with list of schedules (RF-004, RF-012)")
    void getSchedulesByLineId_returns200OkWithSchedules() throws Exception {
        UUID lineId = UUID.randomUUID();
        UUID scheduleId = UUID.randomUUID();
        
        ScheduleDto schedule = new ScheduleDto(
            scheduleId,
            lineId,
            "Test Line",
            "Morning Schedule",
            DayOfWeek.MONDAY,
            OperationalCondition.NORMAL,
            true,
            List.of(),
            Instant.now(),
            Instant.now()
        );
        
        when(scheduleService.getSchedulesByLineId(lineId)).thenReturn(List.of(schedule));
        
        mockMvc.perform(get("/api/v1/lines/{lineId}/schedules", lineId)
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].name").value("Morning Schedule"));
    }

    @Test
    @DisplayName("GET /api/v1/lines/{lineId}/schedules/{scheduleId} returns HTTP 200 OK with schedule (RF-004)")
    void getScheduleById_returns200OkWithSchedule() throws Exception {
        UUID lineId = UUID.randomUUID();
        UUID scheduleId = UUID.randomUUID();
        
        ScheduleDto schedule = new ScheduleDto(
            scheduleId,
            lineId,
            "Test Line",
            "Morning Schedule",
            DayOfWeek.MONDAY,
            OperationalCondition.NORMAL,
            true,
            List.of(),
            Instant.now(),
            Instant.now()
        );
        
        when(scheduleService.getScheduleById(scheduleId)).thenReturn(schedule);
        
        mockMvc.perform(get("/api/v1/lines/{lineId}/schedules/{scheduleId}", lineId, scheduleId)
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.id").value(scheduleId.toString()))
            .andExpect(jsonPath("$.name").value("Morning Schedule"));
    }

    @Test
    @DisplayName("GET /api/v1/lines/{lineId}/schedules/by-condition returns HTTP 200 OK with filtered schedules (RF-005)")
    void getSchedulesByCondition_returns200OkWithFilteredSchedules() throws Exception {
        UUID lineId = UUID.randomUUID();
        UUID scheduleId = UUID.randomUUID();
        
        ScheduleDto schedule = new ScheduleDto(
            scheduleId,
            lineId,
            "Test Line",
            "Monday Schedule",
            DayOfWeek.MONDAY,
            OperationalCondition.NORMAL,
            true,
            List.of(),
            Instant.now(),
            Instant.now()
        );
        
        when(scheduleService.getSchedulesByLineIdAndDayAndCondition(
            lineId, DayOfWeek.MONDAY, OperationalCondition.NORMAL))
            .thenReturn(List.of(schedule));
        
        mockMvc.perform(get("/api/v1/lines/{lineId}/schedules/by-condition", lineId)
                .param("dayOfWeek", "MONDAY")
                .param("operationalCondition", "NORMAL")
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    @DisplayName("GET /api/v1/lines/{lineId}/schedules/by-condition with default condition returns HTTP 200 OK (RF-005)")
    void getSchedulesByCondition_withDefaultCondition_returns200Ok() throws Exception {
        UUID lineId = UUID.randomUUID();
        UUID scheduleId = UUID.randomUUID();
        
        ScheduleDto schedule = new ScheduleDto(
            scheduleId,
            lineId,
            "Test Line",
            "Schedule",
            DayOfWeek.TUESDAY,
            OperationalCondition.NORMAL,
            true,
            List.of(),
            Instant.now(),
            Instant.now()
        );
        
        when(scheduleService.getSchedulesByLineIdAndDayAndCondition(
            lineId, DayOfWeek.TUESDAY, OperationalCondition.NORMAL))
            .thenReturn(List.of(schedule));
        
        mockMvc.perform(get("/api/v1/lines/{lineId}/schedules/by-condition", lineId)
                .param("dayOfWeek", "TUESDAY")
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON));
    }
}
