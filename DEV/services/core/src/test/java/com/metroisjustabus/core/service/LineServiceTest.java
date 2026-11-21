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
import com.metroisjustabus.core.domain.LineRepository;
import com.metroisjustabus.core.dto.LineDto;
import com.metroisjustabus.core.exception.ResourceNotFoundException;

/**
 * Unit tests for LineService business logic.
 * 
 * Traceability:
 * - RF-001: Line consultation functionality
 * - RF-003: Ordered stop sequences
 * - TASK-NET-11: Verifiable completion condition
 */
@ExtendWith(MockitoExtension.class)
class LineServiceTest {

    @Mock
    private LineRepository lineRepository;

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
        
        List<LineDto> result = lineService.getAllLines();
        
        assertThat(result).hasSize(2);
        assertThat(result.get(0).name()).isEqualTo("Line 1");
        assertThat(result.get(1).name()).isEqualTo("Line 2");
    }

    @Test
    @DisplayName("getLineById returns line with details (RF-001, RF-003)")
    void getLineById_returnsLineWithDetails() {
        UUID lineId = UUID.randomUUID();
        Line line = new Line("Test Line", "Test");
        line.setId(lineId);
        line.setActive(true);
        
        when(lineRepository.findByIdAndIsActiveTrue(lineId)).thenReturn(Optional.of(line));
        
        LineDto result = lineService.getLineById(lineId);
        
        assertThat(result.id()).isEqualTo(lineId);
        assertThat(result.name()).isEqualTo("Test Line");
        assertThat(result.isActive()).isTrue();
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
    @DisplayName("getLineById throws ResourceNotFoundException when line is inactive (RF-001)")
    void getLineById_throwsWhenInactive() {
        UUID lineId = UUID.randomUUID();
        Line line = new Line("Test Line", "Test");
        line.setId(lineId);
        line.setActive(false);
        
        when(lineRepository.findByIdAndIsActiveTrue(lineId)).thenReturn(Optional.empty());
        
        assertThatThrownBy(() -> lineService.getLineById(lineId))
            .isInstanceOf(ResourceNotFoundException.class)
            .hasMessageContaining("not found");
    }

    @Test
    @DisplayName("searchLinesByName returns filtered results (RF-001)")
    void searchLinesByName_returnsFilteredResults() {
        Line line1 = new Line("Downtown Line", "Test");
        line1.setId(UUID.randomUUID());
        line1.setActive(true);
        
        Line line2 = new Line("Uptown Line", "Test");
        line2.setId(UUID.randomUUID());
        line2.setActive(true);
        
        when(lineRepository.findByNameContainingIgnoreCase("Downtown")).thenReturn(List.of(line1));
        
        List<LineDto> result = lineService.searchLinesByName("Downtown");
        
        assertThat(result).hasSize(1);
        assertThat(result.get(0).name()).isEqualTo("Downtown Line");
    }

    @Test
    @DisplayName("getLineByIdSummary returns line without stops (RF-001)")
    void getLineByIdSummary_returnsLineWithoutStops() {
        UUID lineId = UUID.randomUUID();
        Line line = new Line("Test Line", "Test");
        line.setId(lineId);
        line.setActive(true);
        
        when(lineRepository.findByIdAndIsActiveTrue(lineId)).thenReturn(Optional.of(line));
        
        LineDto result = lineService.getLineByIdSummary(lineId);
        
        assertThat(result.id()).isEqualTo(lineId);
        assertThat(result.name()).isEqualTo("Test Line");
        assertThat(result.stops()).isEmpty();
    }
}
