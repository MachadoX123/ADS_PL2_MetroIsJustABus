package com.metroisjustabus.core.service;

import com.metroisjustabus.core.domain.*;
import com.metroisjustabus.core.dto.CreateDisruptionRequestDto;
import com.metroisjustabus.core.dto.DisruptionHistoryEntryDto;
import com.metroisjustabus.core.dto.DisruptionResponseDto;
import com.metroisjustabus.core.dto.UpdateDisruptionRequestDto;
import com.metroisjustabus.core.event.OperationalEventPublisher;
import com.metroisjustabus.core.event.OperationalImpact;
import com.metroisjustabus.core.event.OperationalImpactResolver;
import com.metroisjustabus.core.exception.DisruptionAlreadyResolvedException;
import com.metroisjustabus.core.exception.DisruptionNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.repository.query.FluentQuery;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for DisruptionService.
 * Test names follow Method_Scenario_ExpectedResult pattern.
 *
 * Traceability: RF-007, RF-008, RF-009, RF-011, RF-013
 */
@ExtendWith(MockitoExtension.class)
class DisruptionServiceTest {

    @Mock
    private DisruptionRepository disruptionRepository;
    @Mock
    private DisruptionHistoryRepository disruptionHistoryRepository;
    @Mock
    private LineRepository lineRepository;
    @Mock
    private StopRepository stopRepository;
    @Mock
    private PlannedTripRepository plannedTripRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private OperationalEventPublisher eventPublisher;
    @Mock
    private OperationalImpactResolver affected;

    @InjectMocks
    private DisruptionService disruptionService;

    @BeforeEach
    void stubOperationalImpact() {
        lenient().when(affected.disruption(any(Disruption.class), any(Instant.class)))
                .thenReturn(OperationalImpact.EMPTY);
    }

    private User staffUser() {
        User u = new User("staff@test.com", "hash", "Staff", "staff");
        u.setId(UUID.randomUUID());
        return u;
    }

    @Test
    @DisplayName("createDisruption_lineScopeDelay_returnsActiveDisruption")
    void createDisruption_lineScopeDelay_returnsActiveDisruption() {
        UUID lineId = UUID.randomUUID();
        UUID staffId = UUID.randomUUID();
        User staff = staffUser();
        staff.setId(staffId);
        Line line = new Line("Red Line", "desc");
        line.setId(lineId);

        CreateDisruptionRequestDto dto = new CreateDisruptionRequestDto(
                DisruptionType.DELAY, "Heavy traffic", DisruptionScope.LINE,
                lineId, null, null, null, null);

        when(userRepository.findById(staffId)).thenReturn(Optional.of(staff));
        when(lineRepository.findById(lineId)).thenReturn(Optional.of(line));
        when(disruptionRepository.save(any(Disruption.class))).thenAnswer(inv -> {
            Disruption d = inv.getArgument(0);
            d.setId(UUID.randomUUID());
            return d;
        });

        DisruptionResponseDto result = disruptionService.createDisruption(dto, staffId);

        assertThat(result.type()).isEqualTo(DisruptionType.DELAY);
        assertThat(result.status()).isEqualTo(DisruptionStatus.ACTIVE);
        assertThat(result.scopeType()).isEqualTo(DisruptionScope.LINE);
        assertThat(result.lineId()).isEqualTo(lineId);
    }

    @Test
    @DisplayName("createDisruption_stopsScope_returnsDisruptionWithStopIds")
    void createDisruption_stopsScope_returnsDisruptionWithStopIds() {
        UUID staffId = UUID.randomUUID();
        User staff = staffUser();
        staff.setId(staffId);
        List<UUID> stopIds = List.of(UUID.randomUUID(), UUID.randomUUID());

        CreateDisruptionRequestDto dto = new CreateDisruptionRequestDto(
                DisruptionType.CANCELLATION, "Stop closed", DisruptionScope.STOPS,
                null, stopIds, null, null, null);

        when(userRepository.findById(staffId)).thenReturn(Optional.of(staff));
        when(disruptionRepository.save(any(Disruption.class))).thenAnswer(inv -> {
            Disruption d = inv.getArgument(0);
            d.setId(UUID.randomUUID());
            return d;
        });

        DisruptionResponseDto result = disruptionService.createDisruption(dto, staffId);

        assertThat(result.stopIds()).hasSize(2);
        assertThat(result.scopeType()).isEqualTo(DisruptionScope.STOPS);
    }

    @Test
    @DisplayName("createDisruption_lineScopeWithoutLineId_throwsIllegalArgument")
    void createDisruption_lineScopeWithoutLineId_throwsIllegalArgument() {
        UUID staffId = UUID.randomUUID();
        User staff = staffUser();
        staff.setId(staffId);
        CreateDisruptionRequestDto dto = new CreateDisruptionRequestDto(
                DisruptionType.DELAY, "msg", DisruptionScope.LINE,
                null, null, null, null, null);

        when(userRepository.findById(staffId)).thenReturn(Optional.of(staff));

        assertThatThrownBy(() -> disruptionService.createDisruption(dto, staffId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("lineId is required");
    }

    @Test
    @DisplayName("resolveDisruption_activeDisruption_setsStatusResolved")
    void resolveDisruption_activeDisruption_setsStatusResolved() {
        UUID id = UUID.randomUUID();
        Disruption d = new Disruption();
        d.setId(id);
        d.setStatus(DisruptionStatus.ACTIVE);
        d.setType(DisruptionType.DELAY);
        d.setMessage("test");
        d.setScopeType(DisruptionScope.LINE);
        Line line = new Line("Disrupted line", null);
        line.setId(UUID.randomUUID());
        d.setLine(line);
        d.setCreatedBy(staffUser());

        when(disruptionRepository.findByIdForUpdate(id)).thenReturn(Optional.of(d));
        when(disruptionRepository.save(any(Disruption.class))).thenAnswer(inv -> inv.getArgument(0));

        DisruptionResponseDto result = disruptionService.resolveDisruption(id);

        assertThat(result.status()).isEqualTo(DisruptionStatus.RESOLVED);
        assertThat(result.resolvedAt()).isNotNull();
    }

    @Test
    @DisplayName("resolveDisruption_alreadyResolved_isIdempotent")
    void resolveDisruption_alreadyResolved_isIdempotent() {
        UUID id = UUID.randomUUID();
        Disruption d = new Disruption();
        d.setId(id);
        d.setStatus(DisruptionStatus.RESOLVED);
        d.setResolvedAt(Instant.now().minusSeconds(3600));
        d.setType(DisruptionType.DELAY);
        d.setMessage("test");
        d.setScopeType(DisruptionScope.LINE);
        d.setCreatedBy(staffUser());

        when(disruptionRepository.findByIdForUpdate(id)).thenReturn(Optional.of(d));

        DisruptionResponseDto result = disruptionService.resolveDisruption(id);

        assertThat(result.status()).isEqualTo(DisruptionStatus.RESOLVED);
    }

    @Test
    @DisplayName("resolveDisruption_nonExistent_throwsDisruptionNotFound")
    void resolveDisruption_nonExistent_throwsDisruptionNotFound() {
        UUID id = UUID.randomUUID();
        when(disruptionRepository.findByIdForUpdate(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> disruptionService.resolveDisruption(id))
                .isInstanceOf(DisruptionNotFoundException.class);
    }

    @Test
    @DisplayName("updateDisruption_resolvedDisruption_throwsAlreadyResolved")
    void updateDisruption_resolvedDisruption_throwsAlreadyResolved() {
        UUID id = UUID.randomUUID();
        Disruption d = new Disruption();
        d.setId(id);
        d.setStatus(DisruptionStatus.RESOLVED);
        d.setType(DisruptionType.DELAY);
        d.setMessage("test");
        d.setScopeType(DisruptionScope.LINE);
        d.setCreatedBy(staffUser());

        when(disruptionRepository.findByIdForUpdate(id)).thenReturn(Optional.of(d));

        assertThatThrownBy(() -> disruptionService.updateDisruption(id, new UpdateDisruptionRequestDto("new msg", null, null, null, null, null)))
                .isInstanceOf(DisruptionAlreadyResolvedException.class);
    }

    @Test
    @DisplayName("updateDisruption_stopsScopeWithLineId_throwsIllegalArgument")
    void updateDisruption_stopsScopeWithLineId_throwsIllegalArgument() {
        UUID id = UUID.randomUUID();
        Disruption d = new Disruption();
        d.setId(id);
        d.setStatus(DisruptionStatus.ACTIVE);
        d.setType(DisruptionType.CANCELLATION);
        d.setMessage("test");
        d.setScopeType(DisruptionScope.STOPS);
        d.setStopIds(List.of(UUID.randomUUID()));
        d.setCreatedBy(staffUser());

        when(disruptionRepository.findByIdForUpdate(id)).thenReturn(Optional.of(d));

        assertThatThrownBy(() -> disruptionService.updateDisruption(id,
                new UpdateDisruptionRequestDto(null, null, UUID.randomUUID(), null, null, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("lineId cannot be updated on a STOPS-scope disruption");
    }

    @Test
    @DisplayName("updateDisruption_lineScopeWithStopIds_throwsIllegalArgument")
    void updateDisruption_lineScopeWithStopIds_throwsIllegalArgument() {
        UUID id = UUID.randomUUID();
        Disruption d = new Disruption();
        d.setId(id);
        d.setStatus(DisruptionStatus.ACTIVE);
        d.setType(DisruptionType.DELAY);
        d.setMessage("test");
        d.setScopeType(DisruptionScope.LINE);
        d.setCreatedBy(staffUser());

        when(disruptionRepository.findByIdForUpdate(id)).thenReturn(Optional.of(d));

        assertThatThrownBy(() -> disruptionService.updateDisruption(id,
                new UpdateDisruptionRequestDto(null, List.of(UUID.randomUUID()), null, null, null, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("stopIds cannot be updated on a LINE-scope disruption");
    }

    @Test
    @DisplayName("updateDisruption_periodScopeWithPlannedTripId_throwsIllegalArgument")
    void updateDisruption_periodScopeWithPlannedTripId_throwsIllegalArgument() {
        UUID id = UUID.randomUUID();
        Disruption d = new Disruption();
        d.setId(id);
        d.setStatus(DisruptionStatus.ACTIVE);
        d.setType(DisruptionType.OTHER);
        d.setMessage("test");
        d.setScopeType(DisruptionScope.PERIOD);
        d.setCreatedBy(staffUser());

        when(disruptionRepository.findByIdForUpdate(id)).thenReturn(Optional.of(d));

        assertThatThrownBy(() -> disruptionService.updateDisruption(id,
                new UpdateDisruptionRequestDto(null, null, null, UUID.randomUUID(), null, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("plannedTripId cannot be updated on a PERIOD-scope disruption");
    }

    @Test
    @DisplayName("updateDisruption_stopsScopeWithStopIds_succeeds")
    void updateDisruption_stopsScopeWithStopIds_succeeds() {
        UUID id = UUID.randomUUID();
        UUID newStopId = UUID.randomUUID();
        Disruption d = new Disruption();
        d.setId(id);
        d.setStatus(DisruptionStatus.ACTIVE);
        d.setType(DisruptionType.CANCELLATION);
        d.setMessage("old");
        d.setScopeType(DisruptionScope.STOPS);
        d.setStopIds(List.of(UUID.randomUUID()));
        d.setCreatedBy(staffUser());

        when(disruptionRepository.findByIdForUpdate(id)).thenReturn(Optional.of(d));
        when(disruptionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var result = disruptionService.updateDisruption(id,
                new UpdateDisruptionRequestDto("new msg", List.of(newStopId), null, null, null, null));

        assertThat(result.message()).isEqualTo("new msg");
        assertThat(result.stopIds()).containsExactly(newStopId);
    }

    @Test
    @DisplayName("computeStateFromDisruptions_cancellationOverridesDelay_returnsCancelled")
    void computeStateFromDisruptions_cancellationOverridesDelay_returnsCancelled() {
        Disruption delay = new Disruption();
        delay.setType(DisruptionType.DELAY);
        delay.setStatus(DisruptionStatus.ACTIVE);
        Disruption cancel = new Disruption();
        cancel.setType(DisruptionType.CANCELLATION);
        cancel.setStatus(DisruptionStatus.ACTIVE);

        OperationalState state = disruptionService.computeStateFromDisruptions(
                List.of(delay, cancel), Instant.now());

        assertThat(state).isEqualTo(OperationalState.CANCELLED);
    }

    @Test
    @DisplayName("computeStateFromDisruptions_diversionOverridesDelay_returnsDiverted")
    void computeStateFromDisruptions_diversionOverridesDelay_returnsDiverted() {
        Disruption delay = new Disruption();
        delay.setType(DisruptionType.DELAY);
        delay.setStatus(DisruptionStatus.ACTIVE);
        Disruption divert = new Disruption();
        divert.setType(DisruptionType.DIVERSION);
        divert.setStatus(DisruptionStatus.ACTIVE);

        OperationalState state = disruptionService.computeStateFromDisruptions(
                List.of(delay, divert), Instant.now());

        assertThat(state).isEqualTo(OperationalState.DIVERTED);
    }

    @Test
    @DisplayName("computeStateFromDisruptions_cancellationOverridesDiversion_returnsCancelled")
    void computeStateFromDisruptions_cancellationOverridesDiversion_returnsCancelled() {
        Disruption divert = new Disruption();
        divert.setType(DisruptionType.DIVERSION);
        divert.setStatus(DisruptionStatus.ACTIVE);
        Disruption cancel = new Disruption();
        cancel.setType(DisruptionType.CANCELLATION);
        cancel.setStatus(DisruptionStatus.ACTIVE);

        OperationalState state = disruptionService.computeStateFromDisruptions(
                List.of(divert, cancel), Instant.now());

        assertThat(state).isEqualTo(OperationalState.CANCELLED);
    }

    @Test
    @DisplayName("computeStateFromDisruptions_noDisruptions_returnsNormal")
    void computeStateFromDisruptions_noDisruptions_returnsNormal() {
        OperationalState state = disruptionService.computeStateFromDisruptions(
                List.of(), Instant.now());

        assertThat(state).isEqualTo(OperationalState.NORMAL);
    }

    @Test
    @DisplayName("computeStateFromDisruptions_periodExpired_returnsNormal")
    void computeStateFromDisruptions_periodExpired_returnsNormal() {
        Instant now = Instant.now();
        Disruption d = new Disruption();
        d.setType(DisruptionType.DELAY);
        d.setStatus(DisruptionStatus.ACTIVE);
        d.setStartTime(now.minusSeconds(7200));
        d.setEndTime(now.minusSeconds(3600)); // expired 1 hour ago

        OperationalState state = disruptionService.computeStateFromDisruptions(
                List.of(d), now);

        assertThat(state).isEqualTo(OperationalState.NORMAL);
    }

    @Test
    @DisplayName("computeStateFromDisruptions_periodActive_returnsDelayed")
    void computeStateFromDisruptions_periodActive_returnsDelayed() {
        Instant now = Instant.now();
        Disruption d = new Disruption();
        d.setType(DisruptionType.DELAY);
        d.setStatus(DisruptionStatus.ACTIVE);
        d.setStartTime(now.minusSeconds(3600));
        d.setEndTime(now.plusSeconds(3600)); // active for 1 more hour

        OperationalState state = disruptionService.computeStateFromDisruptions(
                List.of(d), now);

        assertThat(state).isEqualTo(OperationalState.DELAYED);
    }

    @Test
    @DisplayName("listDisruptions_withStatusFilter_returnsFilteredList")
    void listDisruptions_withStatusFilter_returnsFilteredList() {
        Disruption active = new Disruption();
        active.setId(UUID.randomUUID());
        active.setStatus(DisruptionStatus.ACTIVE);
        active.setType(DisruptionType.DELAY);
        active.setMessage("test");
        active.setScopeType(DisruptionScope.LINE);
        active.setCreatedBy(staffUser());

        when(disruptionRepository.findAllByStatusOrderByCreatedAtDesc(DisruptionStatus.ACTIVE))
                .thenReturn(List.of(active));

        List<DisruptionResponseDto> result = disruptionService.listDisruptions(DisruptionStatus.ACTIVE);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).status()).isEqualTo(DisruptionStatus.ACTIVE);
    }

    @Test
    @DisplayName("createDisruption_validRequest_appendsCreatedHistoryVersion1")
    void createDisruption_validRequest_appendsCreatedHistoryVersion1() {
        UUID lineId = UUID.randomUUID();
        UUID staffId = UUID.randomUUID();
        User staff = staffUser();
        staff.setId(staffId);
        Line line = new Line("Blue Line", "desc");
        line.setId(lineId);

        CreateDisruptionRequestDto dto = new CreateDisruptionRequestDto(
                DisruptionType.DELAY, "Initial delay message", DisruptionScope.LINE,
                lineId, null, null, null, null);

        when(userRepository.findById(staffId)).thenReturn(Optional.of(staff));
        when(lineRepository.findById(lineId)).thenReturn(Optional.of(line));
        when(disruptionRepository.save(any(Disruption.class))).thenAnswer(inv -> {
            Disruption d = inv.getArgument(0);
            d.setId(UUID.randomUUID());
            return d;
        });

        disruptionService.createDisruption(dto, staffId);

        ArgumentCaptor<DisruptionHistory> captor = ArgumentCaptor.forClass(DisruptionHistory.class);
        verify(disruptionHistoryRepository).save(captor.capture());
        DisruptionHistory savedHistory = captor.getValue();
        assertThat(savedHistory.getVersion()).isEqualTo(1);
        assertThat(savedHistory.getEventType()).isEqualTo(DisruptionHistoryEventType.CREATED);
        assertThat(savedHistory.getMessage()).isEqualTo("Initial delay message");
        assertThat(savedHistory.getLineName()).isEqualTo("Blue Line");
    }

    @Test
    @DisplayName("updateDisruption_activeDisruption_appendsNextVersionHistorySnapshot")
    void updateDisruption_activeDisruption_appendsNextVersionHistorySnapshot() {
        UUID id = UUID.randomUUID();
        User creator = staffUser();
        Disruption d = new Disruption();
        d.setId(id);
        d.setStatus(DisruptionStatus.ACTIVE);
        d.setType(DisruptionType.DELAY);
        d.setMessage("Old message");
        d.setScopeType(DisruptionScope.LINE);
        Line line = new Line("Disrupted line", null);
        line.setId(UUID.randomUUID());
        d.setLine(line);
        d.setCreatedBy(creator);

        when(disruptionRepository.findByIdForUpdate(id)).thenReturn(Optional.of(d));
        when(disruptionRepository.save(any(Disruption.class))).thenAnswer(inv -> inv.getArgument(0));
        when(disruptionHistoryRepository.findMaxVersionByDisruptionId(id)).thenReturn(1);

        disruptionService.updateDisruption(id,
                new UpdateDisruptionRequestDto("Updated message", null, null, null, null, null));

        ArgumentCaptor<DisruptionHistory> captor = ArgumentCaptor.forClass(DisruptionHistory.class);
        verify(disruptionHistoryRepository).save(captor.capture());
        DisruptionHistory snapshot = captor.getValue();
        assertThat(snapshot.getVersion()).isEqualTo(2);
        assertThat(snapshot.getEventType()).isEqualTo(DisruptionHistoryEventType.UPDATED);
        assertThat(snapshot.getMessage()).isEqualTo("Updated message");
    }

    @Test
    @DisplayName("updateDisruption_noOpPatch_skipsHistoryAndEvent")
    void updateDisruption_noOpPatch_skipsHistoryAndEvent() {
        UUID id = UUID.randomUUID();
        Disruption d = new Disruption();
        d.setId(id);
        d.setStatus(DisruptionStatus.ACTIVE);
        d.setType(DisruptionType.DELAY);
        d.setMessage("Same message");
        d.setScopeType(DisruptionScope.LINE);
        d.setCreatedBy(staffUser());

        when(disruptionRepository.findByIdForUpdate(id)).thenReturn(Optional.of(d));

        DisruptionResponseDto result = disruptionService.updateDisruption(id,
                new UpdateDisruptionRequestDto("Same message", null, null, null, null, null));

        assertThat(result.message()).isEqualTo("Same message");
        verify(disruptionRepository, never()).save(any());
        verify(disruptionHistoryRepository, never()).save(any());
        verify(eventPublisher, never()).stageChange(any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("resolveDisruption_alreadyResolved_doesNotAppendDuplicateHistory")
    void resolveDisruption_alreadyResolved_doesNotAppendDuplicateHistory() {
        UUID id = UUID.randomUUID();
        Disruption d = new Disruption();
        d.setId(id);
        d.setStatus(DisruptionStatus.RESOLVED);
        d.setResolvedAt(Instant.now().minusSeconds(60));
        d.setType(DisruptionType.DELAY);
        d.setMessage("Resolved msg");
        d.setScopeType(DisruptionScope.LINE);
        d.setCreatedBy(staffUser());

        when(disruptionRepository.findByIdForUpdate(id)).thenReturn(Optional.of(d));

        disruptionService.resolveDisruption(id);

        verify(disruptionHistoryRepository, never()).save(any());
    }

    @Test
    @DisplayName("getDisruptionHistory_existingDisruption_returnsOrderedRevisions")
    void getDisruptionHistory_existingDisruption_returnsOrderedRevisions() {
        UUID id = UUID.randomUUID();
        User staff = staffUser();
        Disruption d = new Disruption();
        d.setId(id);
        d.setType(DisruptionType.DELAY);
        d.setScopeType(DisruptionScope.LINE);
        d.setStatus(DisruptionStatus.ACTIVE);
        d.setMessage("v1");
        d.setCreatedBy(staff);

        DisruptionHistory rev1 = DisruptionHistory.snapshot(
                d, 1, DisruptionHistoryEventType.CREATED, staff, Instant.now().minusSeconds(120));
        d.setMessage("v2");
        DisruptionHistory rev2 = DisruptionHistory.snapshot(
                d, 2, DisruptionHistoryEventType.UPDATED, staff, Instant.now().minusSeconds(60));

        when(disruptionRepository.existsById(id)).thenReturn(true);
        when(disruptionHistoryRepository.findByDisruptionIdOrderByVersionAsc(id))
                .thenReturn(List.of(rev1, rev2));

        List<DisruptionHistoryEntryDto> history = disruptionService.getDisruptionHistory(id);

        assertThat(history).hasSize(2);
        assertThat(history.get(0).version()).isEqualTo(1);
        assertThat(history.get(0).message()).isEqualTo("v1");
        assertThat(history.get(1).version()).isEqualTo(2);
        assertThat(history.get(1).message()).isEqualTo("v2");
    }

    @Test
    @DisplayName("getDisruptionHistory_unknownDisruption_throwsDisruptionNotFound")
    void getDisruptionHistory_unknownDisruption_throwsDisruptionNotFound() {
        UUID id = UUID.randomUUID();
        when(disruptionRepository.existsById(id)).thenReturn(false);

        assertThatThrownBy(() -> disruptionService.getDisruptionHistory(id))
                .isInstanceOf(DisruptionNotFoundException.class);
    }

    @Test
    @DisplayName("queryDisruptionHistory with out-of-range limit throws IllegalArgumentException")
    void queryDisruptionHistory_limitOutOfRange_throwsIllegalArgument() {
        assertThatThrownBy(() -> disruptionService.queryDisruptionHistory(null, null, null, null, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("limit");
        assertThatThrownBy(() -> disruptionService.queryDisruptionHistory(null, null, null, null, 201))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("limit");
    }

    @Test
    @DisplayName("queryDisruptionHistory with from after to throws IllegalArgumentException")
    void queryDisruptionHistory_fromAfterTo_throwsIllegalArgument() {
        Instant now = Instant.now();
        assertThatThrownBy(() -> disruptionService.queryDisruptionHistory(
                null, null, now.plusSeconds(60), now, 50))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("from");
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("queryDisruptionHistory maps repository results with descending sort and requested limit")
    void queryDisruptionHistory_validFilters_returnsMappedEntries() {
        User staff = staffUser();
        Line line = new Line("Blue Line", "Test description");
        line.setId(UUID.randomUUID());

        Disruption disruption = new Disruption();
        disruption.setType(DisruptionType.DELAY);
        disruption.setMessage("Signal fault");
        disruption.setScopeType(DisruptionScope.LINE);
        disruption.setLine(line);
        disruption.setStatus(DisruptionStatus.ACTIVE);
        disruption.setCreatedBy(staff);

        DisruptionHistory entry = DisruptionHistory.snapshot(
                disruption, 1, DisruptionHistoryEventType.CREATED, staff, Instant.parse("2026-12-08T10:00:00Z"));

        FluentQuery.FetchableFluentQuery<DisruptionHistory> fluentQuery =
                org.mockito.Mockito.mock(FluentQuery.FetchableFluentQuery.class);
        ArgumentCaptor<Sort> sortCaptor = ArgumentCaptor.forClass(Sort.class);
        ArgumentCaptor<Integer> limitCaptor = ArgumentCaptor.forClass(Integer.class);
        when(fluentQuery.sortBy(sortCaptor.capture())).thenReturn(fluentQuery);
        when(fluentQuery.limit(limitCaptor.capture())).thenReturn(fluentQuery);
        when(fluentQuery.all()).thenReturn(List.of(entry));

        when(disruptionHistoryRepository.findBy(any(Specification.class), any()))
                .thenAnswer(invocation -> {
                    Function<FluentQuery.FetchableFluentQuery<DisruptionHistory>, List<DisruptionHistory>> queryFn =
                            invocation.getArgument(1);
                    return queryFn.apply(fluentQuery);
                });

        List<DisruptionHistoryEntryDto> results = disruptionService.queryDisruptionHistory(
                null, DisruptionHistoryEventType.CREATED, null, null, 25);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).eventType()).isEqualTo(DisruptionHistoryEventType.CREATED);
        assertThat(results.get(0).message()).isEqualTo("Signal fault");
        assertThat(results.get(0).lineName()).isEqualTo("Blue Line");
        assertThat(limitCaptor.getValue()).isEqualTo(25);
        assertThat(sortCaptor.getValue().getOrderFor("changedAt").isDescending()).isTrue();
    }
}
