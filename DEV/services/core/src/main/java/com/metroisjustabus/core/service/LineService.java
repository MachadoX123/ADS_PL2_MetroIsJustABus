package com.metroisjustabus.core.service;

import com.metroisjustabus.core.domain.Line;
import com.metroisjustabus.core.domain.LineRepository;
import com.metroisjustabus.core.dto.LineDto;
import com.metroisjustabus.core.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Service for Line business logic.
 * Aligned with design.md Migration Plan.
 */
@Service
@Transactional(readOnly = true)
public class LineService {

    private final LineRepository lineRepository;

    public LineService(LineRepository lineRepository) {
        this.lineRepository = lineRepository;
    }

    public List<LineDto> getAllLines() {
        return lineRepository.findAllByIsActiveTrueOrderByNameAsc()
                .stream()
                .map(LineDto::summaryFromEntity)
                .toList();
    }

    public List<LineDto> getAllLinesWithDetails() {
        return lineRepository.findAllByIsActiveTrue()
                .stream()
                .map(LineDto::fromEntity)
                .toList();
    }

    public LineDto getLineById(UUID id) {
        Line line = lineRepository.findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException("LINE_NOT_FOUND", "Line with id " + id + " not found"));
        return LineDto.fromEntity(line);
    }

    public LineDto getLineByIdSummary(UUID id) {
        Line line = lineRepository.findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException("LINE_NOT_FOUND", "Line with id " + id + " not found"));
        return LineDto.summaryFromEntity(line);
    }

    public List<LineDto> searchLinesByName(String name) {
        return lineRepository.findByNameContainingIgnoreCase(name)
                .stream()
                .map(LineDto::summaryFromEntity)
                .toList();
    }
}
