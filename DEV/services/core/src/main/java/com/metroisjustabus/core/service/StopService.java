package com.metroisjustabus.core.service;

import com.metroisjustabus.core.domain.Stop;
import com.metroisjustabus.core.domain.StopRepository;
import com.metroisjustabus.core.dto.StopDto;
import com.metroisjustabus.core.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Service for Stop business logic.
 * Aligned with design.md Migration Plan.
 */
@Service
@Transactional(readOnly = true)
public class StopService {

    private final StopRepository stopRepository;

    public StopService(StopRepository stopRepository) {
        this.stopRepository = stopRepository;
    }

    public List<StopDto> getAllStops() {
        return stopRepository.findAllByOrderByNameAsc()
                .stream()
                .map(StopDto::summaryFromEntity)
                .toList();
    }

    public List<StopDto> getAllStopsWithDetails() {
        return stopRepository.findAll()
                .stream()
                .map(StopDto::fromEntity)
                .toList();
    }

    public StopDto getStopById(UUID id) {
        Stop stop = stopRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("STOP_NOT_FOUND", "Stop with id " + id + " not found"));
        return StopDto.fromEntity(stop);
    }

    public List<StopDto> getStopsByLineId(UUID lineId) {
        return stopRepository.findByLineIdOrderBySequence(lineId)
                .stream()
                .map(StopDto::fromEntity)
                .toList();
    }

    public List<StopDto> searchStopsByName(String name) {
        return stopRepository.findByNameContainingIgnoreCase(name)
                .stream()
                .map(StopDto::summaryFromEntity)
                .toList();
    }

    public List<UUID> getLineIdsByStopId(UUID stopId) {
        Stop stop = stopRepository.findById(stopId)
                .orElseThrow(() -> new ResourceNotFoundException("STOP_NOT_FOUND", "Stop with id " + stopId + " not found"));
        return stop.getLineStops().stream()
                .map(ls -> ls.getLine().getId())
                .toList();
    }
}
