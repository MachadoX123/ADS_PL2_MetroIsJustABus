package com.metroisjustabus.core.service;

import com.metroisjustabus.core.domain.Line;
import com.metroisjustabus.core.domain.LineRepository;
import com.metroisjustabus.core.domain.OperationalState;
import com.metroisjustabus.core.dto.LineDto;
import com.metroisjustabus.core.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Service for Line business logic.
 * Computes operationalState from active disruptions (RF-011).
 */
@Service
@Transactional(readOnly = true)
public class LineService {

    private final LineRepository lineRepository;
    private final DisruptionService disruptionService;

    public LineService(LineRepository lineRepository, DisruptionService disruptionService) {
        this.lineRepository = lineRepository;
        this.disruptionService = disruptionService;
    }

    public List<LineDto> getAllLines() {
        return lineRepository.findAllByIsActiveTrueOrderByNameAsc()
                .stream()
                .map(line -> LineDto.summaryFromEntity(line, disruptionService.computeLineState(line.getId(), Instant.now())))
                .toList();
    }

    public List<LineDto> getAllLinesWithDetails() {
        return lineRepository.findAllByIsActiveTrue()
                .stream()
                .map(line -> LineDto.fromEntity(line, disruptionService.computeLineState(line.getId(), Instant.now())))
                .toList();
    }

    public LineDto getLineById(UUID id) {
        Line line = lineRepository.findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException("LINE_NOT_FOUND", "Line with id " + id + " not found"));
        return LineDto.fromEntity(line, disruptionService.computeLineState(id, Instant.now()));
    }

    public LineDto getLineByIdSummary(UUID id) {
        Line line = lineRepository.findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException("LINE_NOT_FOUND", "Line with id " + id + " not found"));
        return LineDto.summaryFromEntity(line, disruptionService.computeLineState(id, Instant.now()));
    }

    public List<LineDto> searchLinesByName(String name) {
        return lineRepository.findByNameContainingIgnoreCaseAndIsActiveTrue(name)
                .stream()
                .map(line -> LineDto.summaryFromEntity(line, disruptionService.computeLineState(line.getId(), Instant.now())))
                .toList();
    }
}
