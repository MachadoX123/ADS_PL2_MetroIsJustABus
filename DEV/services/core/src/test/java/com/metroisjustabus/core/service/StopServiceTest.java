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
import com.metroisjustabus.core.domain.LineStop;
import com.metroisjustabus.core.domain.OperationalState;
import com.metroisjustabus.core.domain.Stop;
import com.metroisjustabus.core.domain.StopRepository;
import com.metroisjustabus.core.dto.StopDto;
import com.metroisjustabus.core.exception.ResourceNotFoundException;

/**
 * Unit tests for StopService business logic.
 *
 * Traceability:
 * - RF-002: Stop consultation functionality
 * - RF-011: operationalState from disruptions
 */
@ExtendWith(MockitoExtension.class)
class StopServiceTest {

    @Mock
    private StopRepository stopRepository;

    @Mock
    private DisruptionService disruptionService;

    @InjectMocks
    private StopService stopService;

    @Test
    @DisplayName("getAllStops returns list of stop summaries (RF-002)")
    void getAllStops_returnsStopSummaries() {
        Stop stop1 = new Stop("Stop 1", 0.0, 0.0, "Test");
        stop1.setId(UUID.randomUUID());
        Stop stop2 = new Stop("Stop 2", 1.0, 1.0, "Test");
        stop2.setId(UUID.randomUUID());

        when(stopRepository.findAllByIsActiveTrueOrderByNameAsc()).thenReturn(List.of(stop1, stop2));
        when(disruptionService.computeStopState(any(), any(Instant.class))).thenReturn(OperationalState.NORMAL);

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

        when(stopRepository.findByIdAndIsActiveTrue(stopId)).thenReturn(Optional.of(stop));
        when(disruptionService.computeStopState(any(), any(Instant.class))).thenReturn(OperationalState.DIVERTED);

        StopDto result = stopService.getStopById(stopId);

        assertThat(result.id()).isEqualTo(stopId);
        assertThat(result.name()).isEqualTo("Test Stop");
        assertThat(result.operationalState()).isEqualTo(OperationalState.DIVERTED);
    }

    @Test
    @DisplayName("getStopById throws ResourceNotFoundException when stop not found (RF-002)")
    void getStopById_throwsWhenNotFound() {
        UUID stopId = UUID.randomUUID();
        when(stopRepository.findByIdAndIsActiveTrue(stopId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> stopService.getStopById(stopId))
            .isInstanceOf(ResourceNotFoundException.class)
            .hasMessageContaining("not found");
    }

    @Test
    @DisplayName("getStopsByLineId returns stops for a line (RF-002)")
    void getStopsByLineId_returnsStopsForLine() {
        UUID lineId = UUID.randomUUID();
        Stop stop = new Stop("Stop", 0.0, 0.0, "Test");
        stop.setId(UUID.randomUUID());

        when(stopRepository.findByLineIdOrderBySequence(lineId)).thenReturn(List.of(stop));
        when(disruptionService.computeStopState(any(), any(Instant.class))).thenReturn(OperationalState.NORMAL);

        List<StopDto> result = stopService.getStopsByLineId(lineId);

        assertThat(result).hasSize(1);
    }

    @Test
    @DisplayName("searchStopsByName returns filtered stops (RF-002)")
    void searchStopsByName_returnsFilteredStops() {
        Stop stop = new Stop("Central", 0.0, 0.0, "Test");
        stop.setId(UUID.randomUUID());

        when(stopRepository.findByNameContainingIgnoreCaseAndIsActiveTrue("Central")).thenReturn(List.of(stop));
        when(disruptionService.computeStopState(any(), any(Instant.class))).thenReturn(OperationalState.NORMAL);

        List<StopDto> result = stopService.searchStopsByName("Central");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).name()).isEqualTo("Central");
    }

    @Test
    @DisplayName("getLineIdsByStopId returns line IDs for a stop (RF-002)")
    void getLineIdsByStopId_returnsLineIds() {
        UUID stopId = UUID.randomUUID();
        Stop stop = new Stop("Stop", 0.0, 0.0, "Test");
        stop.setId(stopId);
        Line line = new Line("Line", "desc");
        line.setId(UUID.randomUUID());
        LineStop ls = new LineStop(line, stop, 1);
        stop.setLineStops(List.of(ls));

        when(stopRepository.findByIdAndIsActiveTrue(stopId)).thenReturn(Optional.of(stop));

        List<UUID> result = stopService.getLineIdsByStopId(stopId);

        assertThat(result).hasSize(1);
    }
}
