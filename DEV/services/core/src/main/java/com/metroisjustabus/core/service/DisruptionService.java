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
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Service managing disruption lifecycle and operational state computation.
 *
 * Traceability:
 * - RF-007: Staff registers disruptions (DELAY, CANCELLATION, DIVERSION, OTHER)
 * - RF-008: Disruption scope (LINE, STOPS, TRIPS, PERIOD)
 * - RF-009: Staff updates and resolves disruptions
 * - RF-011: Active disruptions reflected in passenger info
 * - RF-013: Current state of affected daily occurrences
 */
@Service
@Transactional
public class DisruptionService {

    private final DisruptionRepository disruptionRepository;
    private final DisruptionHistoryRepository disruptionHistoryRepository;
    private final LineRepository lineRepository;
    private final StopRepository stopRepository;
    private final PlannedTripRepository plannedTripRepository;
    private final UserRepository userRepository;
    private final OperationalEventPublisher eventPublisher;
    private final OperationalImpactResolver affected;

    public DisruptionService(
            DisruptionRepository disruptionRepository,
            DisruptionHistoryRepository disruptionHistoryRepository,
            LineRepository lineRepository,
            StopRepository stopRepository,
            PlannedTripRepository plannedTripRepository,
            UserRepository userRepository,
            OperationalEventPublisher eventPublisher,
            OperationalImpactResolver affected) {
        this.disruptionRepository = disruptionRepository;
        this.disruptionHistoryRepository = disruptionHistoryRepository;
        this.lineRepository = lineRepository;
        this.stopRepository = stopRepository;
        this.plannedTripRepository = plannedTripRepository;
        this.userRepository = userRepository;
        this.eventPublisher = eventPublisher;
        this.affected = affected;
    }

    /**
     * Creates a new disruption (RF-007, RF-008). Validates scope-specific fields.
     */
    public DisruptionResponseDto createDisruption(CreateDisruptionRequestDto dto, UUID staffUserId) {
        User staff = userRepository.findById(staffUserId)
                .orElseThrow(() -> new DisruptionNotFoundException("Staff user not found"));

        // Validate scope-specific fields (RF-008)
        validateScopeFields(dto);

        Disruption disruption = new Disruption();
        disruption.setType(dto.type());
        disruption.setMessage(dto.message().strip());
        disruption.setScopeType(dto.scopeType());
        disruption.setStartTime(databasePrecision(dto.startTime()));
        disruption.setEndTime(databasePrecision(dto.endTime()));
        disruption.setStatus(DisruptionStatus.ACTIVE);
        disruption.setCreatedBy(staff);

        switch (dto.scopeType()) {
            case LINE -> {
                Line line = lineRepository.findById(dto.lineId())
                        .orElseThrow(() -> new DisruptionNotFoundException("Line not found: " + dto.lineId()));
                disruption.setLine(line);
            }
            case STOPS -> disruption.setStopIds(dto.stopIds());
            case TRIPS -> {
                PlannedTrip trip = plannedTripRepository.findById(dto.plannedTripId())
                        .orElseThrow(() -> new DisruptionNotFoundException("Planned trip not found: " + dto.plannedTripId()));
                disruption.setPlannedTrip(trip);
            }
            case PERIOD -> {
                // Period-only disruption: no target resource, just time window
            }
        }

        Disruption saved = disruptionRepository.save(disruption);
        disruptionHistoryRepository.save(DisruptionHistory.snapshot(
                saved, 1, DisruptionHistoryEventType.CREATED, staff,
                saved.getCreatedAt() != null ? saved.getCreatedAt() : Instant.now()));
        stage("DISRUPTION_CREATED", saved, affected.disruption(saved, Instant.now()));
        return DisruptionResponseDto.fromEntity(saved, stopRepository);
    }

    /**
     * Updates an existing ACTIVE disruption (RF-009, RF-055).
     */
    public DisruptionResponseDto updateDisruption(UUID id, UpdateDisruptionRequestDto dto) {
        return updateDisruption(id, dto, null);
    }

    /**
     * Updates an existing ACTIVE disruption and appends an immutable history snapshot (RF-009, RF-055).
     * Acquires a pessimistic write lock to serialize concurrent version increments, and skips
     * revision creation / event emission when the patch makes no effective change.
     */
    public DisruptionResponseDto updateDisruption(UUID id, UpdateDisruptionRequestDto dto, UUID staffUserId) {
        Disruption disruption = findForWrite(id);

        if (disruption.getStatus() == DisruptionStatus.RESOLVED) {
            throw new DisruptionAlreadyResolvedException("Cannot update a resolved disruption");
        }

        // Validate that only fields matching the current scopeType are modified (RF-008)
        validateUpdateScopeFields(disruption.getScopeType(), dto);
        if (dto.stopIds() != null && dto.stopIds().isEmpty()) {
            throw new IllegalArgumentException("stopIds must contain at least one stop for STOPS scope");
        }
        if (dto.startTime() != null || dto.endTime() != null) {
            Instant start = dto.startTime() == null ? disruption.getStartTime() : dto.startTime();
            Instant end = dto.endTime() == null ? disruption.getEndTime() : dto.endTime();
            validatePeriodOrder(databasePrecision(start), databasePrecision(end));
        }

        Instant changedAt = Instant.now();
        var previous = DisruptionFields.from(disruption);
        var before = affected.disruption(disruption, changedAt);
        boolean changed = false;

        String normalizedMessage = (dto.message() != null && !dto.message().isBlank())
                ? dto.message().strip()
                : null;
        if (normalizedMessage != null && !Objects.equals(normalizedMessage, disruption.getMessage())) {
            disruption.setMessage(normalizedMessage);
            changed = true;
        }
        Instant normalizedStart = databasePrecision(dto.startTime());
        if (normalizedStart != null && !Objects.equals(normalizedStart, disruption.getStartTime())) {
            disruption.setStartTime(normalizedStart);
            changed = true;
        }
        Instant normalizedEnd = databasePrecision(dto.endTime());
        if (normalizedEnd != null && !Objects.equals(normalizedEnd, disruption.getEndTime())) {
            disruption.setEndTime(normalizedEnd);
            changed = true;
        }
        if (dto.stopIds() != null && !Objects.equals(dto.stopIds(), disruption.getStopIds())) {
            disruption.setStopIds(dto.stopIds());
            changed = true;
        }
        if (dto.lineId() != null) {
            Line line = lineRepository.findById(dto.lineId())
                    .orElseThrow(() -> new DisruptionNotFoundException("Line not found: " + dto.lineId()));
            UUID currentLineId = disruption.getLine() != null ? disruption.getLine().getId() : null;
            if (!Objects.equals(dto.lineId(), currentLineId)) {
                disruption.setLine(line);
                changed = true;
            }
        }
        if (dto.plannedTripId() != null) {
            PlannedTrip trip = plannedTripRepository.findById(dto.plannedTripId())
                    .orElseThrow(() -> new DisruptionNotFoundException("Planned trip not found: " + dto.plannedTripId()));
            UUID currentTripId = disruption.getPlannedTrip() != null ? disruption.getPlannedTrip().getId() : null;
            if (!Objects.equals(dto.plannedTripId(), currentTripId)) {
                disruption.setPlannedTrip(trip);
                changed = true;
            }
        }

        if (!changed) {
            return DisruptionResponseDto.fromEntity(disruption, stopRepository);
        }

        Disruption saved = disruptionRepository.save(disruption);
        int nextVersion = disruptionHistoryRepository.findMaxVersionByDisruptionId(saved.getId()) + 1;
        disruptionHistoryRepository.save(DisruptionHistory.snapshot(
                saved, nextVersion, DisruptionHistoryEventType.UPDATED,
                resolveActor(staffUserId, saved), changedAt));
        if (!previous.equals(DisruptionFields.from(saved))) {
            stage("DISRUPTION_UPDATED", saved, before.union(affected.disruption(saved, changedAt)));
        }
        return DisruptionResponseDto.fromEntity(saved, stopRepository);
    }

    /**
     * Resolves an ACTIVE disruption, transitioning it to RESOLVED (RF-009, RF-055).
     * Idempotent: resolving an already-resolved disruption returns it unchanged.
     */
    public DisruptionResponseDto resolveDisruption(UUID id) {
        return resolveDisruption(id, null);
    }

    /**
     * Resolves an ACTIVE disruption and appends an immutable RESOLVED revision snapshot (RF-009, RF-055).
     * Acquires a pessimistic write lock so concurrent resolves remain strictly idempotent without
     * duplicating history revisions or colliding on version numbers.
     */
    public DisruptionResponseDto resolveDisruption(UUID id, UUID staffUserId) {
        Disruption disruption = findForWrite(id);

        if (disruption.getStatus() == DisruptionStatus.RESOLVED) {
            return DisruptionResponseDto.fromEntity(disruption, stopRepository);
        }

        Instant resolvedAt = Instant.now();
        var before = affected.disruption(disruption, resolvedAt);
        disruption.setStatus(DisruptionStatus.RESOLVED);
        disruption.setResolvedAt(resolvedAt);
        Disruption saved = disruptionRepository.save(disruption);
        int nextVersion = disruptionHistoryRepository.findMaxVersionByDisruptionId(saved.getId()) + 1;
        disruptionHistoryRepository.save(DisruptionHistory.snapshot(
                saved, nextVersion, DisruptionHistoryEventType.RESOLVED,
                resolveActor(staffUserId, saved), resolvedAt));
        stage("DISRUPTION_RESOLVED", saved, before);
        return DisruptionResponseDto.fromEntity(saved, stopRepository);
    }

    private static final int MIN_HISTORY_LIMIT = 1;
    private static final int MAX_HISTORY_LIMIT = 200;

    /**
     * Retrieves the immutable chronological revision history of a disruption (RF-055, RF-056).
     */
    @Transactional(readOnly = true)
    public List<DisruptionHistoryEntryDto> getDisruptionHistory(UUID id) {
        if (!disruptionRepository.existsById(id)) {
            throw new DisruptionNotFoundException("Disruption not found: " + id);
        }
        return disruptionHistoryRepository.findByDisruptionIdOrderByVersionAsc(id).stream()
                .map(DisruptionHistoryEntryDto::fromEntity)
                .toList();
    }

    /**
     * Queries disruption revision activity across disruptions for staff consultation (RF-056).
     * Results are returned in reverse chronological order (most recent revision first).
     */
    @Transactional(readOnly = true)
    public List<DisruptionHistoryEntryDto> queryDisruptionHistory(
            UUID disruptionId,
            DisruptionHistoryEventType eventType,
            Instant from,
            Instant to,
            int limit) {
        if (limit < MIN_HISTORY_LIMIT || limit > MAX_HISTORY_LIMIT) {
            throw new IllegalArgumentException(
                    "limit must be between " + MIN_HISTORY_LIMIT + " and " + MAX_HISTORY_LIMIT);
        }
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("from must not be after to");
        }

        Specification<DisruptionHistory> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (disruptionId != null) {
                predicates.add(cb.equal(root.get("disruptionId"), disruptionId));
            }
            if (eventType != null) {
                predicates.add(cb.equal(root.get("eventType"), eventType));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("changedAt"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("changedAt"), to));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Sort sort = Sort.by(
                Sort.Order.desc("changedAt"),
                Sort.Order.desc("version"),
                Sort.Order.desc("id"));

        return disruptionHistoryRepository.findBy(spec, query -> query.sortBy(sort).limit(limit).all()).stream()
                .map(DisruptionHistoryEntryDto::fromEntity)
                .toList();
    }

    private User resolveActor(UUID staffUserId, Disruption disruption) {
        if (staffUserId == null) {
            return disruption.getCreatedBy();
        }
        return userRepository.findById(staffUserId).orElse(disruption.getCreatedBy());
    }

    private static Instant databasePrecision(Instant instant) {
        return instant == null ? null : instant.truncatedTo(ChronoUnit.MICROS);
    }

    private void stage(String eventType, Disruption disruption, OperationalImpact impact) {
        UUID target = switch (disruption.getScopeType()) {
            case LINE -> disruption.getLine() == null ? null : disruption.getLine().getId();
            case TRIPS -> disruption.getPlannedTrip() == null ? null : disruption.getPlannedTrip().getId();
            case STOPS, PERIOD -> null;
        };
        eventPublisher.stageChange(eventType, disruption.getId(), disruption.getScopeType().name(), target,
                impact, disruption.getMessage());
    }

    private record DisruptionFields(String message, Instant start, Instant end, UUID lineId, UUID tripId,
                                    Set<UUID> stopIds) {
        private static DisruptionFields from(Disruption disruption) {
            return new DisruptionFields(disruption.getMessage(), disruption.getStartTime(), disruption.getEndTime(),
                    disruption.getLine() == null ? null : disruption.getLine().getId(),
                    disruption.getPlannedTrip() == null ? null : disruption.getPlannedTrip().getId(),
                    disruption.getStopIds() == null ? Set.of() : Set.copyOf(disruption.getStopIds()));
        }
    }

    private Disruption findForWrite(UUID id) {
        return disruptionRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new DisruptionNotFoundException("Disruption not found: " + id));
    }

    /**
     * Retrieves a single disruption by ID.
     */
    @Transactional(readOnly = true)
    public DisruptionResponseDto getDisruption(UUID id) {
        Disruption disruption = disruptionRepository.findById(id)
                .orElseThrow(() -> new DisruptionNotFoundException("Disruption not found: " + id));
        return DisruptionResponseDto.fromEntity(disruption, stopRepository);
    }

    /**
     * Lists disruptions, optionally filtered by status (RF-009, RF-051).
     */
    @Transactional(readOnly = true)
    public List<DisruptionResponseDto> listDisruptions(DisruptionStatus statusFilter) {
        List<Disruption> disruptions = (statusFilter != null)
                ? disruptionRepository.findAllByStatusOrderByCreatedAtDesc(statusFilter)
                : disruptionRepository.findAllByOrderByCreatedAtDesc();
        return disruptions.stream()
                .map(d -> DisruptionResponseDto.fromEntity(d, stopRepository))
                .toList();
    }

    /**
     * Computes the operational state for a line based on active disruptions (RF-011).
     * Checks LINE-scope, TRIPS-scope (via schedule), and STOPS-scope (on the line's stops).
     * Precedence: CANCELLED > DIVERTED > DELAYED > NORMAL.
     */
    @Transactional(readOnly = true)
    public OperationalState computeLineState(UUID lineId, Instant referenceTime) {
        Instant ref = referenceTime != null ? referenceTime : Instant.now();
        List<Disruption> all = new ArrayList<>();
        all.addAll(disruptionRepository.findActiveByLineIdIncludingTrips(lineId));
        // Also check STOPS-scope disruptions on any stop served by this line
        List<Disruption> stopDisruptions = disruptionRepository.findActiveByLineStops(lineId);
        all.addAll(stopDisruptions);
        // Also include PERIOD-scope disruptions (apply globally)
        all.addAll(disruptionRepository.findAllByStatus(DisruptionStatus.ACTIVE).stream()
                .filter(d -> d.getScopeType() == com.metroisjustabus.core.domain.DisruptionScope.PERIOD)
                .toList());
        return computeStateFromDisruptions(all, ref);
    }

    /**
     * Computes the operational state for a stop based on active disruptions (RF-011).
     * Checks STOPS-scope (direct), LINE-scope (if the stop is on a disrupted line), and PERIOD.
     */
    @Transactional(readOnly = true)
    public OperationalState computeStopState(UUID stopId, Instant referenceTime) {
        Instant ref = referenceTime != null ? referenceTime : Instant.now();
        List<Disruption> all = new ArrayList<>();
        // Direct STOPS-scope disruptions containing this stop
        all.addAll(disruptionRepository.findActiveByStopId(stopId.toString()));
        // LINE-scope disruptions for any line serving this stop
        Optional<Stop> stopOpt = stopRepository.findById(stopId);
        if (stopOpt.isPresent()) {
            for (LineStop ls : stopOpt.get().getLineStops()) {
                if (ls.getLine().isActive()) {
                    all.addAll(disruptionRepository.findActiveByLineId(ls.getLine().getId()));
                }
            }
        }
        // PERIOD-scope applies globally
        all.addAll(disruptionRepository.findAllByStatus(DisruptionStatus.ACTIVE).stream()
                .filter(d -> d.getScopeType() == com.metroisjustabus.core.domain.DisruptionScope.PERIOD)
                .toList());
        return computeStateFromDisruptions(all, ref);
    }

    /**
     * Computes the operational state for a planned trip based on active disruptions (RF-013).
     * Checks TRIPS-scope, LINE-scope (via schedule's line), STOPS-scope (via trip's stops), and PERIOD.
     */
    @Transactional(readOnly = true)
    public OperationalState computeTripState(UUID tripId, Instant referenceTime) {
        Instant ref = referenceTime != null ? referenceTime : Instant.now();
        List<Disruption> all = new ArrayList<>();
        all.addAll(disruptionRepository.findActiveByPlannedTripId(tripId));
        Optional<PlannedTrip> tripOpt = plannedTripRepository.findById(tripId);
        if (tripOpt.isPresent()) {
            PlannedTrip trip = tripOpt.get();
            UUID lineId = trip.getSchedule().getLine().getId();
            all.addAll(disruptionRepository.findActiveByLineId(lineId));
            all.addAll(disruptionRepository.findActiveByLineStops(lineId));
            // Check stops served by this specific trip
            for (DailyOccurrence occ : trip.getDailyOccurrences()) {
                all.addAll(disruptionRepository.findActiveByStopId(occ.getStop().getId().toString()));
            }
        }
        // PERIOD-scope applies globally
        all.addAll(disruptionRepository.findAllByStatus(DisruptionStatus.ACTIVE).stream()
                .filter(d -> d.getScopeType() == com.metroisjustabus.core.domain.DisruptionScope.PERIOD)
                .toList());
        return computeStateFromDisruptions(all, ref);
    }

    /**
     * Computes the operational state for a single daily occurrence (RF-013).
     * An occurrence is affected by: STOPS-scope disruptions on its stop,
     * TRIPS-scope on its parent trip, LINE-scope on the trip's line, and PERIOD-scope.
     */
    @Transactional(readOnly = true)
    public OperationalState computeOccurrenceState(DailyOccurrence occurrence, Instant referenceTime) {
        Instant ref = referenceTime != null ? referenceTime : Instant.now();
        List<Disruption> all = new ArrayList<>();
        UUID stopId = occurrence.getStop().getId();
        UUID tripId = occurrence.getPlannedTrip().getId();
        all.addAll(disruptionRepository.findActiveByStopId(stopId.toString()));
        all.addAll(disruptionRepository.findActiveByPlannedTripId(tripId));
        UUID lineId = occurrence.getPlannedTrip().getSchedule().getLine().getId();
        all.addAll(disruptionRepository.findActiveByLineId(lineId));
        // PERIOD-scope applies globally
        all.addAll(disruptionRepository.findAllByStatus(DisruptionStatus.ACTIVE).stream()
                .filter(d -> d.getScopeType() == com.metroisjustabus.core.domain.DisruptionScope.PERIOD)
                .toList());
        return computeStateFromDisruptions(all, ref);
    }

    /**
     * Computes operational state from a list of disruptions using precedence rules.
     * CANCELLED > DIVERTED > DELAYED > NORMAL. OTHER type maps to NORMAL.
     */
    OperationalState computeStateFromDisruptions(List<Disruption> disruptions, Instant referenceTime) {
        OperationalState state = OperationalState.NORMAL;
        for (Disruption d : disruptions) {
            if (!d.isActiveAt(referenceTime)) {
                continue;
            }
            OperationalState disruptionState = mapTypeToState(d.getType());
            if (disruptionState.ordinal() > state.ordinal()) {
                state = disruptionState;
            }
        }
        return state;
    }

    /**
     * Maps a disruption type to its operational state.
     * CANCELLATION -> CANCELLED, DIVERSION -> DIVERTED, DELAY -> DELAYED, OTHER -> NORMAL.
     */
    private OperationalState mapTypeToState(DisruptionType type) {
        return switch (type) {
            case CANCELLATION -> OperationalState.CANCELLED;
            case DIVERSION -> OperationalState.DIVERTED;
            case DELAY -> OperationalState.DELAYED;
            case OTHER -> OperationalState.NORMAL;
        };
    }

    /**
     * Validates that an update only modifies fields allowed for the disruption's current scope (RF-008).
     * Throws IllegalArgumentException (mapped to 400) if a scope-incompatible field is set.
     */
    private void validateUpdateScopeFields(DisruptionScope scopeType, UpdateDisruptionRequestDto dto) {
        switch (scopeType) {
            case LINE -> {
                if (dto.stopIds() != null) {
                    throw new IllegalArgumentException("stopIds cannot be updated on a LINE-scope disruption");
                }
                if (dto.plannedTripId() != null) {
                    throw new IllegalArgumentException("plannedTripId cannot be updated on a LINE-scope disruption");
                }
            }
            case STOPS -> {
                if (dto.lineId() != null) {
                    throw new IllegalArgumentException("lineId cannot be updated on a STOPS-scope disruption");
                }
                if (dto.plannedTripId() != null) {
                    throw new IllegalArgumentException("plannedTripId cannot be updated on a STOPS-scope disruption");
                }
            }
            case TRIPS -> {
                if (dto.lineId() != null) {
                    throw new IllegalArgumentException("lineId cannot be updated on a TRIPS-scope disruption");
                }
                if (dto.stopIds() != null) {
                    throw new IllegalArgumentException("stopIds cannot be updated on a TRIPS-scope disruption");
                }
            }
            case PERIOD -> {
                if (dto.lineId() != null) {
                    throw new IllegalArgumentException("lineId cannot be updated on a PERIOD-scope disruption");
                }
                if (dto.stopIds() != null) {
                    throw new IllegalArgumentException("stopIds cannot be updated on a PERIOD-scope disruption");
                }
                if (dto.plannedTripId() != null) {
                    throw new IllegalArgumentException("plannedTripId cannot be updated on a PERIOD-scope disruption");
                }
            }
        }
    }

    /**
     * Validates that scope-specific fields are correctly set (RF-008).
     */
    private void validateScopeFields(CreateDisruptionRequestDto dto) {
        switch (dto.scopeType()) {
            case LINE -> {
                if (dto.lineId() == null) {
                    throw new IllegalArgumentException("lineId is required for LINE scope");
                }
            }
            case STOPS -> {
                if (dto.stopIds() == null || dto.stopIds().isEmpty()) {
                    throw new IllegalArgumentException("stopIds must contain at least one stop for STOPS scope");
                }
            }
            case TRIPS -> {
                if (dto.plannedTripId() == null) {
                    throw new IllegalArgumentException("plannedTripId is required for TRIPS scope");
                }
            }
            case PERIOD -> {
                if (dto.startTime() == null || dto.endTime() == null) {
                    throw new IllegalArgumentException("startTime and endTime are required for PERIOD scope");
                }
                validatePeriodOrder(databasePrecision(dto.startTime()), databasePrecision(dto.endTime()));
            }
        }
    }

    private void validatePeriodOrder(Instant start, Instant end) {
        if (start != null && end != null && !end.isAfter(start)) {
            throw new IllegalArgumentException("endTime must be after startTime");
        }
    }
}
