package com.metroisjustabus.core.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.metroisjustabus.core.domain.Line;
import com.metroisjustabus.core.domain.LineRepository;
import com.metroisjustabus.core.domain.OperationalState;
import com.metroisjustabus.core.dto.LineDto;
import com.metroisjustabus.core.exception.ResourceNotFoundException;

/**
 * Unit tests for LineService business logic.
 *
 * Traceability:
 * - RF-001: Line consultation functionality
 * - RF-003: Ordered stop sequences
 * - RF-011: operationalState from disruptions
 */
@ExtendWith(MockitoExtension.class)
class LineServiceTest {

    @Mock
    private LineRepository lineRepository;

    @Mock
    private DisruptionService disruptionService;

    @InjectMocks
    private LineService lineService;

    @Test
    @DisplayName("getAllLines returns list of line summaries (RF-001)")
    void getAllLines_returnsLineSummaries() {
        Line line1 = new Line("Line 1", "Description 1");
        line1.setId(UUID.randomUUID());
        line1.setActive(true);

        Line line2 = new Line("Line 2", "Description 2");
        line2.setId(UUID.randomUUID());
        line2.setActive(true);

        when(lineRepository.findAllByIsActiveTrueOrderByNameAsc()).thenReturn(List.of(line1, line2));
        when(disruptionService.computeLineState(any(), any(Instant.class))).thenReturn(OperationalState.NORMAL);

        List<LineDto> result = lineService.getAllLines();

        assertThat(result).hasSize(2);
        assertThat(result.get(0).name()).isEqualTo("Line 1");
        assertThat(result.get(1).name()).isEqualTo("Line 2");
        assertThat(result.get(0).operationalState()).isEqualTo(OperationalState.NORMAL);
    }

    @Test
    @DisplayName("getLineById returns line with details (RF-001, RF-003)")
    void getLineById_returnsLineWithDetails() {
        UUID lineId = UUID.randomUUID();
        Line line = new Line("Test Line", "Test");
        line.setId(lineId);
        line.setActive(true);

        when(lineRepository.findByIdAndIsActiveTrue(lineId)).thenReturn(Optional.of(line));
        when(disruptionService.computeLineState(any(), any(Instant.class))).thenReturn(OperationalState.DELAYED);

        LineDto result = lineService.getLineById(lineId);

        assertThat(result.id()).isEqualTo(lineId);
        assertThat(result.name()).isEqualTo("Test Line");
        assertThat(result.isActive()).isTrue();
        assertThat(result.operationalState()).isEqualTo(OperationalState.DELAYED);
    }

    @Test
    @DisplayName("getLineById throws ResourceNotFoundException when line not found (RF-001)")
    void getLineById_throwsWhenNotFound() {
        UUID lineId = UUID.randomUUID();
        when(lineRepository.findByIdAndIsActiveTrue(lineId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> lineService.getLineById(lineId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("not found");
    }

    @Test
    @DisplayName("getLineByIdSummary returns line summary (RF-001)")
    void getLineByIdSummary_returnsLineSummary() {
        UUID lineId = UUID.randomUUID();
        Line line = new Line("Test Line", "Test");
        line.setId(lineId);
        line.setActive(true);

        when(lineRepository.findByIdAndIsActiveTrue(lineId)).thenReturn(Optional.of(line));
        when(disruptionService.computeLineState(any(), any(Instant.class))).thenReturn(OperationalState.NORMAL);

        LineDto result = lineService.getLineByIdSummary(lineId);

        assertThat(result.id()).isEqualTo(lineId);
        assertThat(result.stops()).isEmpty();
    }

    @Test
    @DisplayName("searchLinesByName returns filtered lines (RF-001)")
    void searchLinesByName_returnsFilteredLines() {
        Line line = new Line("Downtown Express", "Test");
        line.setId(UUID.randomUUID());

        when(lineRepository.findByNameContainingIgnoreCaseAndIsActiveTrue("Downtown")).thenReturn(List.of(line));
        when(disruptionService.computeLineState(any(), any(Instant.class))).thenReturn(OperationalState.NORMAL);

        List<LineDto> result = lineService.searchLinesByName("Downtown");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).name()).isEqualTo("Downtown Express");
    }

    @Test
    @DisplayName("getAllLinesWithDetails returns lines with stops (RF-001, RF-003)")
    void getAllLinesWithDetails_returnsLinesWithStops() {
        Line line = new Line("Test Line", "Test");
        line.setId(UUID.randomUUID());
        line.setActive(true);

        when(lineRepository.findAllByIsActiveTrue()).thenReturn(List.of(line));
        when(disruptionService.computeLineState(any(), any(Instant.class))).thenReturn(OperationalState.NORMAL);

        List<LineDto> result = lineService.getAllLinesWithDetails();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).name()).isEqualTo("Test Line");
    }
}
