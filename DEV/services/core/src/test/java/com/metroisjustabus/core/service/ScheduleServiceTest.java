package com.metroisjustabus.core.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.metroisjustabus.core.domain.Line;
import com.metroisjustabus.core.domain.Schedule;
import com.metroisjustabus.core.domain.ScheduleRepository;
import com.metroisjustabus.core.domain.DayOfWeek;
import com.metroisjustabus.core.domain.OperationalCondition;
import com.metroisjustabus.core.dto.ScheduleDto;
import com.metroisjustabus.core.exception.ResourceNotFoundException;

/**
 * Unit tests for ScheduleService business logic.
 * 
 * Traceability:
 * - RF-004, RF-005, RF-006: Schedule consultation with variation support
 * - TASK-NET-13: Verifiable completion condition
 */
@ExtendWith(MockitoExtension.class)
class ScheduleServiceTest {

    @Mock
    private ScheduleRepository scheduleRepository;

    @InjectMocks
    private ScheduleService scheduleService;

    @Test
    @DisplayName("getSchedulesByLineId returns list of schedule summaries (RF-004)")
    void getSchedulesByLineId_returnsScheduleSummaries() {
        UUID lineId = UUID.randomUUID();
        Line line = new Line("Test Line", "Test");
        line.setId(lineId);
        
        Schedule schedule1 = new Schedule(line, "Morning", DayOfWeek.MONDAY, OperationalCondition.NORMAL);
        schedule1.setId(UUID.randomUUID());
        schedule1.setActive(true);
        
        Schedule schedule2 = new Schedule(line, "Evening", DayOfWeek.MONDAY, OperationalCondition.NORMAL);
        schedule2.setId(UUID.randomUUID());
        schedule2.setActive(true);
        
        when(scheduleRepository.findByLineIdAndIsActiveTrueOrderByDayOfWeekAsc(lineId))
            .thenReturn(List.of(schedule1, schedule2));
        
        List<ScheduleDto> result = scheduleService.getSchedulesByLineId(lineId);
        
        assertThat(result).hasSize(2);
        assertThat(result.get(0).name()).isEqualTo("Morning");
        assertThat(result.get(1).name()).isEqualTo("Evening");
    }

    @Test
    @DisplayName("getScheduleById returns schedule with details (RF-004)")
    void getScheduleById_returnsScheduleWithDetails() {
        UUID scheduleId = UUID.randomUUID();
        Line line = new Line("Test Line", "Test");
        line.setId(UUID.randomUUID());
        
        Schedule schedule = new Schedule(line, "Morning", DayOfWeek.MONDAY, OperationalCondition.NORMAL);
        schedule.setId(scheduleId);
        schedule.setActive(true);
        
        when(scheduleRepository.findByIdAndIsActiveTrue(scheduleId)).thenReturn(Optional.of(schedule));
        
        ScheduleDto result = scheduleService.getScheduleById(scheduleId);
        
        assertThat(result.id()).isEqualTo(scheduleId);
        assertThat(result.name()).isEqualTo("Morning");
        assertThat(result.dayOfWeek()).isEqualTo(DayOfWeek.MONDAY);
        assertThat(result.operationalCondition()).isEqualTo(OperationalCondition.NORMAL);
    }

    @Test
    @DisplayName("getScheduleById throws ResourceNotFoundException when schedule not found (RF-004)")
    void getScheduleById_throwsWhenNotFound() {
        UUID scheduleId = UUID.randomUUID();
        
        when(scheduleRepository.findByIdAndIsActiveTrue(scheduleId)).thenReturn(Optional.empty());
        
        assertThatThrownBy(() -> scheduleService.getScheduleById(scheduleId))
            .isInstanceOf(ResourceNotFoundException.class)
            .hasMessageContaining("not found");
    }

    @Test
    @DisplayName("getScheduleById throws ResourceNotFoundException when schedule is inactive (RF-004)")
    void getScheduleById_throwsWhenInactive() {
        UUID scheduleId = UUID.randomUUID();
        Line line = new Line("Test Line", "Test");
        line.setId(UUID.randomUUID());
        
        Schedule schedule = new Schedule(line, "Morning", DayOfWeek.MONDAY, OperationalCondition.NORMAL);
        schedule.setId(scheduleId);
        schedule.setActive(false);
        
        when(scheduleRepository.findByIdAndIsActiveTrue(scheduleId)).thenReturn(Optional.empty());
        
        assertThatThrownBy(() -> scheduleService.getScheduleById(scheduleId))
            .isInstanceOf(ResourceNotFoundException.class)
            .hasMessageContaining("not found");
    }

    @Test
    @DisplayName("getSchedulesByLineIdAndDayAndCondition returns filtered schedules (RF-005)")
    void getSchedulesByLineIdAndDayAndCondition_returnsFilteredSchedules() {
        UUID lineId = UUID.randomUUID();
        Line line = new Line("Test Line", "Test");
        line.setId(lineId);
        
        Schedule schedule1 = new Schedule(line, "Weekday", DayOfWeek.MONDAY, OperationalCondition.NORMAL);
        schedule1.setId(UUID.randomUUID());
        schedule1.setActive(true);
        
        Schedule schedule2 = new Schedule(line, "Weekend", DayOfWeek.SATURDAY, OperationalCondition.WEEKEND);
        schedule2.setId(UUID.randomUUID());
        schedule2.setActive(true);
        
        when(scheduleRepository.findByLineIdAndDayOfWeekAndOperationalCondition(
            lineId, DayOfWeek.MONDAY, OperationalCondition.NORMAL))
            .thenReturn(List.of(schedule1));
        
        List<ScheduleDto> result = scheduleService.getSchedulesByLineIdAndDayAndCondition(
            lineId, DayOfWeek.MONDAY, OperationalCondition.NORMAL);
        
        assertThat(result).hasSize(1);
        assertThat(result.get(0).dayOfWeek()).isEqualTo(DayOfWeek.MONDAY);
        assertThat(result.get(0).operationalCondition()).isEqualTo(OperationalCondition.NORMAL);
    }

    @Test
    @DisplayName("getSchedulesByLineIdWithDetails returns schedules with planned trips (RF-006)")
    void getSchedulesByLineIdWithDetails_returnsSchedulesWithDetails() {
        UUID lineId = UUID.randomUUID();
        Line line = new Line("Test Line", "Test");
        line.setId(lineId);
        
        Schedule schedule = new Schedule(line, "Morning", DayOfWeek.MONDAY, OperationalCondition.NORMAL);
        schedule.setId(UUID.randomUUID());
        schedule.setActive(true);
        
        when(scheduleRepository.findByLineIdAndIsActiveTrue(lineId)).thenReturn(List.of(schedule));
        
        List<ScheduleDto> result = scheduleService.getSchedulesByLineIdWithDetails(lineId);
        
        assertThat(result).hasSize(1);
        assertThat(result.get(0).plannedTrips()).isNotNull();
    }
}
