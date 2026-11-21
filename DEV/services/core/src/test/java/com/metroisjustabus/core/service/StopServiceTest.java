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

import com.metroisjustabus.core.domain.Stop;
import com.metroisjustabus.core.domain.StopRepository;
import com.metroisjustabus.core.domain.LineStop;
import com.metroisjustabus.core.domain.Line;
import com.metroisjustabus.core.dto.StopDto;
import com.metroisjustabus.core.exception.ResourceNotFoundException;

/**
 * Unit tests for StopService business logic.
 * 
 * Traceability:
 * - RF-002: Stop consultation functionality
 * - RF-002: Stop with serving lines
 * - TASK-NET-12: Verifiable completion condition
 */
@ExtendWith(MockitoExtension.class)
class StopServiceTest {

    @Mock
    private StopRepository stopRepository;

    @InjectMocks
    private StopService stopService;

    @Test
    @DisplayName("getAllStops returns list of stop summaries (RF-002)")
    void getAllStops_returnsStopSummaries() {
        Stop stop1 = new Stop("Stop 1", 0.0, 0.0, "Test");
        stop1.setId(UUID.randomUUID());
        
        Stop stop2 = new Stop("Stop 2", 1.0, 1.0, "Test");
        stop2.setId(UUID.randomUUID());
        
        when(stopRepository.findAllByOrderByNameAsc()).thenReturn(List.of(stop1, stop2));
        
        List<StopDto> result = stopService.getAllStops();
        
        assertThat(result).hasSize(2);
        assertThat(result.get(0).name()).isEqualTo("Stop 1");
        assertThat(result.get(1).name()).isEqualTo("Stop 2");
    }

    @Test
    @DisplayName("getStopById returns stop with details (RF-002)")
    void getStopById_returnsStopWithDetails() {
        UUID stopId = UUID.randomUUID();
        Stop stop = new Stop("Test Stop", 0.0, 0.0, "Test");
        stop.setId(stopId);
        
        when(stopRepository.findById(stopId)).thenReturn(Optional.of(stop));
        
        StopDto result = stopService.getStopById(stopId);
        
        assertThat(result.id()).isEqualTo(stopId);
        assertThat(result.name()).isEqualTo("Test Stop");
        assertThat(result.latitude()).isEqualTo(0.0);
        assertThat(result.longitude()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("getStopById throws ResourceNotFoundException when stop not found (RF-002)")
    void getStopById_throwsWhenNotFound() {
        UUID stopId = UUID.randomUUID();
        
        when(stopRepository.findById(stopId)).thenReturn(Optional.empty());
        
        assertThatThrownBy(() -> stopService.getStopById(stopId))
            .isInstanceOf(ResourceNotFoundException.class)
            .hasMessageContaining("not found");
    }

    @Test
    @DisplayName("getStopsByLineId returns stops for a line (RF-002)")
    void getStopsByLineId_returnsStopsForLine() {
        UUID lineId = UUID.randomUUID();
        Stop stop1 = new Stop("Stop A", 0.0, 0.0, "Test");
        stop1.setId(UUID.randomUUID());
        Stop stop2 = new Stop("Stop B", 1.0, 1.0, "Test");
        stop2.setId(UUID.randomUUID());
        
        when(stopRepository.findByLineIdOrderBySequence(lineId)).thenReturn(List.of(stop1, stop2));
        
        List<StopDto> result = stopService.getStopsByLineId(lineId);
        
        assertThat(result).hasSize(2);
    }

    @Test
    @DisplayName("getLineIdsByStopId returns line IDs serving a stop (RF-002)")
    void getLineIdsByStopId_returnsLineIds() {
        UUID stopId = UUID.randomUUID();
        UUID lineId1 = UUID.randomUUID();
        UUID lineId2 = UUID.randomUUID();
        
        Stop stop = new Stop("Test Stop", 0.0, 0.0, "Test");
        stop.setId(stopId);
        
        Line line1 = new Line("Line 1", "Test");
        line1.setId(lineId1);
        Line line2 = new Line("Line 2", "Test");
        line2.setId(lineId2);
        
        LineStop ls1 = new LineStop(line1, stop, 1);
        LineStop ls2 = new LineStop(line2, stop, 2);
        stop.setLineStops(List.of(ls1, ls2));
        
        when(stopRepository.findById(stopId)).thenReturn(Optional.of(stop));
        
        List<UUID> result = stopService.getLineIdsByStopId(stopId);
        
        assertThat(result).hasSize(2);
        assertThat(result).containsExactlyInAnyOrder(lineId1, lineId2);
    }

    @Test
    @DisplayName("getLineIdsByStopId throws ResourceNotFoundException when stop not found (RF-002)")
    void getLineIdsByStopId_throwsWhenNotFound() {
        UUID stopId = UUID.randomUUID();
        
        when(stopRepository.findById(stopId)).thenReturn(Optional.empty());
        
        assertThatThrownBy(() -> stopService.getLineIdsByStopId(stopId))
            .isInstanceOf(ResourceNotFoundException.class)
            .hasMessageContaining("not found");
    }

    @Test
    @DisplayName("searchStopsByName returns filtered results (RF-002)")
    void searchStopsByName_returnsFilteredResults() {
        Stop stop1 = new Stop("Central Station", 0.0, 0.0, "Test");
        stop1.setId(UUID.randomUUID());
        
        when(stopRepository.findByNameContainingIgnoreCase("Central")).thenReturn(List.of(stop1));
        
        List<StopDto> result = stopService.searchStopsByName("Central");
        
        assertThat(result).hasSize(1);
        assertThat(result.get(0).name()).isEqualTo("Central Station");
    }
}
