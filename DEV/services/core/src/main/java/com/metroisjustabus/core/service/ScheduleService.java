package com.metroisjustabus.core.service;

import com.metroisjustabus.core.domain.DayOfWeek;
import com.metroisjustabus.core.domain.OperationalCondition;
import com.metroisjustabus.core.domain.Schedule;
import com.metroisjustabus.core.domain.ScheduleRepository;
import com.metroisjustabus.core.dto.ScheduleDto;
import com.metroisjustabus.core.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Service for Schedule business logic.
 * Supports schedule variation by day of week and operational conditions (RF-005).
 * Aligned with design.md Migration Plan.
 */
@Service
@Transactional(readOnly = true)
public class ScheduleService {

    private final ScheduleRepository scheduleRepository;

    public ScheduleService(ScheduleRepository scheduleRepository) {
        this.scheduleRepository = scheduleRepository;
    }

    public List<ScheduleDto> getSchedulesByLineId(UUID lineId) {
        return scheduleRepository.findByLineIdAndIsActiveTrueOrderByDayOfWeekAsc(lineId)
                .stream()
                .map(ScheduleDto::summaryFromEntity)
                .toList();
    }

    public List<ScheduleDto> getSchedulesByLineIdWithDetails(UUID lineId) {
        return scheduleRepository.findByLineIdAndIsActiveTrue(lineId)
                .stream()
                .map(ScheduleDto::fromEntity)
                .toList();
    }

    public ScheduleDto getScheduleById(UUID id) {
        Schedule schedule = scheduleRepository.findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException("SCHEDULE_NOT_FOUND", "Schedule with id " + id + " not found"));
        return ScheduleDto.fromEntity(schedule);
    }

    public List<ScheduleDto> getSchedulesByLineIdAndDayAndCondition(
            UUID lineId, DayOfWeek dayOfWeek, OperationalCondition operationalCondition) {
        return scheduleRepository.findByLineIdAndDayOfWeekAndOperationalCondition(
                lineId, dayOfWeek, operationalCondition)
                .stream()
                .map(ScheduleDto::fromEntity)
                .toList();
    }
}
