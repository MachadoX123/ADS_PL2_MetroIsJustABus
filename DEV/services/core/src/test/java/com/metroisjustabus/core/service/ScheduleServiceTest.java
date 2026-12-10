package com.metroisjustabus.core.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.Time;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.metroisjustabus.core.domain.DailyOccurrence;
import com.metroisjustabus.core.domain.DayOfWeek;
import com.metroisjustabus.core.domain.Direction;
import com.metroisjustabus.core.domain.Line;
import com.metroisjustabus.core.domain.OperationalCondition;
import com.metroisjustabus.core.domain.OperationalState;
import com.metroisjustabus.core.domain.PlannedTrip;
import com.metroisjustabus.core.domain.Schedule;
import com.metroisjustabus.core.domain.ScheduleRepository;
import com.metroisjustabus.core.domain.Stop;
import com.metroisjustabus.core.dto.ScheduleDto;
import com.metroisjustabus.core.dto.UpdateScheduleRequestDto;
import com.metroisjustabus.core.exception.ResourceNotFoundException;
import com.metroisjustabus.core.staff.timetable.StaffTimetableDto.UpdateSchedule;
import com.metroisjustabus.core.staff.timetable.StaffTimetableService;
import jakarta.persistence.EntityManager;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * Unit tests for ScheduleService business logic.
 *
 * Traceability:
 * - RF-004, RF-005, RF-006: Schedule consultation
 * - RF-011: operationalState from disruptions
 * - RF-043: schedule mutations publish ScheduleChanged
 */
@ExtendWith(MockitoExtension.class)
class ScheduleServiceTest {

    @Mock
    private ScheduleRepository scheduleRepository;

    @Mock
    private DisruptionService disruptionService;

    @Mock
    private StaffTimetableService staffTimetable;

    @Mock
    private EntityManager entities;

    @InjectMocks
    private ScheduleService scheduleService;

    private Schedule makeSchedule(UUID id, UUID lineId) {
        Line line = new Line("Test Line", "desc");
        line.setId(lineId);
        Schedule s = new Schedule(line, "Morning", DayOfWeek.MONDAY, OperationalCondition.NORMAL);
        s.setId(id);
        s.setActive(true);
        return s;
    }

    @Test
    @DisplayName("getSchedulesByLineId returns schedules for a line (RF-004)")
    void getSchedulesByLineId_returnsSchedules() {
        UUID lineId = UUID.randomUUID();
        Schedule s = makeSchedule(UUID.randomUUID(), lineId);

        when(scheduleRepository.findByLineIdAndIsActiveTrueOrderByDayOfWeekAsc(lineId)).thenReturn(List.of(s));
        when(disruptionService.computeLineState(any(), any(Instant.class))).thenReturn(OperationalState.NORMAL);

        List<ScheduleDto> result = scheduleService.getSchedulesByLineId(lineId);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).operationalState()).isEqualTo(OperationalState.NORMAL);
    }

    @Test
    @DisplayName("getScheduleById returns schedule with details (RF-004)")
    void getScheduleById_returnsSchedule() {
        UUID lineId = UUID.randomUUID();
        UUID scheduleId = UUID.randomUUID();
        Schedule s = makeSchedule(scheduleId, lineId);

        when(scheduleRepository.findByIdAndIsActiveTrue(scheduleId)).thenReturn(Optional.of(s));
        when(disruptionService.computeLineState(any(), any(Instant.class))).thenReturn(OperationalState.DELAYED);

        ScheduleDto result = scheduleService.getScheduleById(scheduleId);

        assertThat(result.id()).isEqualTo(scheduleId);
        assertThat(result.operationalState()).isEqualTo(OperationalState.DELAYED);
    }

    @Test
    @DisplayName("getScheduleById throws when not found (RF-004)")
    void getScheduleById_throwsWhenNotFound() {
        UUID id = UUID.randomUUID();
        when(scheduleRepository.findByIdAndIsActiveTrue(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> scheduleService.getScheduleById(id))
            .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("getSchedulesByLineIdAndDayAndCondition returns filtered schedules (RF-005)")
    void getSchedulesByCondition_returnsFiltered() {
        UUID lineId = UUID.randomUUID();
        Schedule s = makeSchedule(UUID.randomUUID(), lineId);

        when(scheduleRepository.findActiveByLineAndCondition(
                lineId, DayOfWeek.MONDAY.name(), OperationalCondition.NORMAL.name())).thenReturn(List.of(s));
        when(disruptionService.computeLineState(any(), any(Instant.class))).thenReturn(OperationalState.NORMAL);

        List<ScheduleDto> result = scheduleService.getSchedulesByLineIdAndDayAndCondition(
                lineId, DayOfWeek.MONDAY, OperationalCondition.NORMAL);

        assertThat(result).hasSize(1);
    }

    @Test
    @DisplayName("updateSchedule delegates to the staff timetable and refreshes the response")
    void updateSchedule_legacyRequest_delegatesToStaffTimetable() {
        UUID lineId = UUID.randomUUID();
        UUID scheduleId = UUID.randomUUID();
        Schedule s = makeSchedule(scheduleId, lineId);

        when(scheduleRepository.findById(scheduleId)).thenReturn(Optional.of(s));
        org.mockito.Mockito.doAnswer(invocation -> {
            s.setDayOfWeek(DayOfWeek.SATURDAY);
            return null;
        }).when(entities).refresh(s);
        when(disruptionService.computeLineState(any(), any(Instant.class))).thenReturn(OperationalState.NORMAL);

        UpdateScheduleRequestDto dto = new UpdateScheduleRequestDto(null, DayOfWeek.SATURDAY, null, null);
        ScheduleDto result = scheduleService.updateSchedule(lineId, scheduleId, dto);

        assertThat(result.dayOfWeek()).isEqualTo(DayOfWeek.SATURDAY);
        verify(staffTimetable).updateSchedule(lineId, scheduleId, new UpdateSchedule(null, DayOfWeek.SATURDAY, null, null));
    }

    @Test
    @DisplayName("updateSchedule throws when schedule not found")
    void updateSchedule_scheduleNotFound_skipsResponseLookup() {
        UUID line = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        doThrow(new ResourceNotFoundException("SCHEDULE_NOT_FOUND", "Missing schedule"))
                .when(staffTimetable).updateSchedule(eq(line), eq(id), any(UpdateSchedule.class));

        assertThatThrownBy(() -> scheduleService.updateSchedule(line, id, new UpdateScheduleRequestDto("X", null, null, null)))
            .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(scheduleRepository);
    }

    @Test
    @DisplayName("getSchedulesByLineIdWithDetails orders trips by departure time even when unsorted")
    void getSchedulesByLineIdWithDetails_ordersTripsChronologically() {
        UUID lineId = UUID.randomUUID();
        Schedule s = makeSchedule(UUID.randomUUID(), lineId);
        Stop stop = new Stop("São Sebastião", 38.73, -9.15, "desc");
        stop.setId(UUID.randomUUID());

        PlannedTrip lateTrip = new PlannedTrip(s, "B-L-2300", 45, Direction.CIRCULAR);
        lateTrip.setId(UUID.randomUUID());
        lateTrip.setDailyOccurrences(List.of(new DailyOccurrence(lateTrip, stop, Time.valueOf("23:00:00"), 1)));

        PlannedTrip earlyTrip = new PlannedTrip(s, "B-L-0600", 40, Direction.CIRCULAR);
        earlyTrip.setId(UUID.randomUUID());
        earlyTrip.setDailyOccurrences(List.of(new DailyOccurrence(earlyTrip, stop, Time.valueOf("06:00:00"), 1)));

        s.setPlannedTrips(List.of(lateTrip, earlyTrip));

        when(scheduleRepository.findByLineIdAndIsActiveTrue(lineId)).thenReturn(List.of(s));
        when(disruptionService.computeLineState(any(), any(Instant.class))).thenReturn(OperationalState.NORMAL);
        when(disruptionService.computeTripState(any(), any(Instant.class))).thenReturn(OperationalState.NORMAL);
        when(disruptionService.computeOccurrenceState(any(), any(Instant.class))).thenReturn(OperationalState.NORMAL);

        List<ScheduleDto> result = scheduleService.getSchedulesByLineIdWithDetails(lineId);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).plannedTrips())
            .extracting(t -> t.tripNumber())
            .containsExactly("B-L-0600", "B-L-2300");
    }
}
