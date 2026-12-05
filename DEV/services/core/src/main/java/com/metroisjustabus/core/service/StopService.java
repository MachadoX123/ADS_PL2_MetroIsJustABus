package com.metroisjustabus.core.service;

import com.metroisjustabus.core.domain.OperationalState;
import com.metroisjustabus.core.domain.Stop;
import com.metroisjustabus.core.domain.StopRepository;
import com.metroisjustabus.core.dto.StopDto;
import com.metroisjustabus.core.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Service for Stop business logic.
 * Computes operationalState from active disruptions (RF-011).
 */
@Service
@Transactional(readOnly = true)
public class StopService {

    private final StopRepository stopRepository;
    private final DisruptionService disruptionService;

    public StopService(StopRepository stopRepository, DisruptionService disruptionService) {
        this.stopRepository = stopRepository;
        this.disruptionService = disruptionService;
    }

    public List<StopDto> getAllStops() {
        return stopRepository.findAllByIsActiveTrueOrderByNameAsc()
                .stream()
                .map(stop -> StopDto.summaryFromEntity(stop, disruptionService.computeStopState(stop.getId(), Instant.now())))
                .toList();
    }

    public List<StopDto> getAllStopsWithDetails() {
        return stopRepository.findAllByIsActiveTrue()
                .stream()
                .map(stop -> StopDto.fromEntity(stop, disruptionService.computeStopState(stop.getId(), Instant.now())))
                .toList();
    }

    public StopDto getStopById(UUID id) {
        Stop stop = stopRepository.findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException("STOP_NOT_FOUND", "Stop with id " + id + " not found"));
        return StopDto.fromEntity(stop, disruptionService.computeStopState(id, Instant.now()));
    }

    public List<StopDto> getStopsByLineId(UUID lineId) {
        return stopRepository.findByLineIdOrderBySequence(lineId)
                .stream()
                .map(stop -> StopDto.fromEntity(stop, disruptionService.computeStopState(stop.getId(), Instant.now())))
                .toList();
    }

    public List<StopDto> searchStopsByName(String name) {
        return stopRepository.findByNameContainingIgnoreCaseAndIsActiveTrue(name)
                .stream()
                .map(stop -> StopDto.summaryFromEntity(stop, disruptionService.computeStopState(stop.getId(), Instant.now())))
                .toList();
    }

    public List<UUID> getLineIdsByStopId(UUID stopId) {
        Stop stop = stopRepository.findByIdAndIsActiveTrue(stopId)
                .orElseThrow(() -> new ResourceNotFoundException("STOP_NOT_FOUND", "Stop with id " + stopId + " not found"));
        return stop.getLineStops().stream()
                .filter(lineStop -> lineStop.getLine().isActive())
                .map(ls -> ls.getLine().getId())
                .toList();
    }
}
