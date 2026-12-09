package com.metroisjustabus.core.event;

import com.metroisjustabus.core.domain.DayOfWeek;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/** Published resources and the service dates on which their planned trips are affected. */
public record OperationalImpact(Set<UUID> lineIds, Set<UUID> stopIds, Set<UUID> plannedTripIds,
                                Set<OccurrenceImpact> occurrenceImpact) {

    public static final OperationalImpact EMPTY = new OperationalImpact(Set.of(), Set.of(), Set.of(), Set.of());

    public OperationalImpact {
        lineIds = Set.copyOf(lineIds);
        stopIds = Set.copyOf(stopIds);
        plannedTripIds = Set.copyOf(plannedTripIds);
        occurrenceImpact = Set.copyOf(occurrenceImpact);
    }

    public OperationalImpact union(OperationalImpact other) {
        return new OperationalImpact(union(lineIds, other.lineIds), union(stopIds, other.stopIds),
                union(plannedTripIds, other.plannedTripIds), union(occurrenceImpact, other.occurrenceImpact));
    }

    private static <T> Set<T> union(Set<T> left, Set<T> right) {
        var result = new LinkedHashSet<>(left);
        result.addAll(right);
        return result;
    }

    public record OccurrenceImpact(UUID plannedTripId, DayOfWeek dayOfWeek, LocalDate fromDate,
                                   LocalDate throughDate) { }
}
