package com.metroisjustabus.core.service;

import com.metroisjustabus.core.domain.DayOfWeek;
import com.metroisjustabus.core.domain.OperationalCondition;
import com.metroisjustabus.core.domain.OperationalState;
import com.metroisjustabus.core.domain.PlannedTrip;
import com.metroisjustabus.core.domain.Schedule;
import com.metroisjustabus.core.domain.ScheduleRepository;
import com.metroisjustabus.core.dto.PlannedTripDto;
import com.metroisjustabus.core.dto.ScheduleDto;
import com.metroisjustabus.core.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Service for Schedule business logic.
 * Computes operationalState from active disruptions on the parent line (RF-011).
 */
@Service
@Transactional(readOnly = true)
public class ScheduleService {

    private final ScheduleRepository scheduleRepository;
    private final DisruptionService disruptionService;

    public ScheduleService(ScheduleRepository scheduleRepository, DisruptionService disruptionService) {
        this.scheduleRepository = scheduleRepository;
        this.disruptionService = disruptionService;
    }

    public List<ScheduleDto> getSchedulesByLineId(UUID lineId) {
        OperationalState lineState = disruptionService.computeLineState(lineId, Instant.now());
        return scheduleRepository.findByLineIdAndIsActiveTrueOrderByDayOfWeekAsc(lineId)
                .stream()
                .map(s -> ScheduleDto.summaryFromEntity(s, lineState))
                .toList();
    }

    public List<ScheduleDto> getSchedulesByLineIdWithDetails(UUID lineId) {
        Instant now = Instant.now();
        OperationalState lineState = disruptionService.computeLineState(lineId, now);
        return scheduleRepository.findByLineIdAndIsActiveTrue(lineId)
                .stream()
                .map(s -> {
                    List<PlannedTripDto> trips = (s.getPlannedTrips() != null)
                            ? s.getPlannedTrips().stream()
                                .filter(PlannedTrip::isActive)
                                .map(t -> PlannedTripDto.fromEntity(t,
                                        disruptionService.computeTripState(t.getId(), now),
                                        occ -> disruptionService.computeOccurrenceState(occ, now)))
                                .toList()
                            : List.of();
                    return new ScheduleDto(
                            s.getId(), s.getLine().getId(), s.getLine().getName(),
                            s.getName(), s.getDayOfWeek(), s.getOperationalCondition(),
                            s.isActive(), trips, lineState, s.getCreatedAt(), s.getUpdatedAt());
                })
                .toList();
    }

    public ScheduleDto getScheduleById(UUID id) {
        Schedule schedule = scheduleRepository.findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException("SCHEDULE_NOT_FOUND", "Schedule with id " + id + " not found"));
        OperationalState lineState = disruptionService.computeLineState(schedule.getLine().getId(), Instant.now());
        return ScheduleDto.fromEntity(schedule, lineState);
    }

    public List<ScheduleDto> getSchedulesByLineIdAndDayAndCondition(
            UUID lineId, DayOfWeek dayOfWeek, OperationalCondition operationalCondition) {
        OperationalState lineState = disruptionService.computeLineState(lineId, Instant.now());
        return scheduleRepository.findActiveByLineAndCondition(lineId, dayOfWeek.name(), operationalCondition.name())
                .stream()
                .map(s -> ScheduleDto.fromEntity(s, lineState))
                .toList();
    }
}
