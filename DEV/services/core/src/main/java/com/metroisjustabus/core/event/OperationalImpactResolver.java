package com.metroisjustabus.core.event;

import com.metroisjustabus.core.domain.DayOfWeek;
import com.metroisjustabus.core.domain.Disruption;
import com.metroisjustabus.core.domain.ScheduledTripTimes;
import com.metroisjustabus.core.event.OperationalImpact.OccurrenceImpact;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class OperationalImpactResolver {

    private static final String PUBLISHED_TRIPS = """
            FROM lines line
            LEFT JOIN schedules schedule ON schedule.line_id = line.id AND schedule.is_active
            LEFT JOIN planned_trips trip ON trip.schedule_id = schedule.id AND trip.is_active
            WHERE line.is_active
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final Clock serviceClock;

    public OperationalImpactResolver(NamedParameterJdbcTemplate jdbc, Clock serviceClock) {
        this.jdbc = jdbc;
        this.serviceClock = serviceClock;
    }

    public OperationalImpact publishedLine(UUID lineId) {
        return timetableImpact(" AND line.id = :id AND schedule.id IS NOT NULL", lineId, true);
    }

    public OperationalImpact publishedSchedule(UUID scheduleId) {
        return timetableImpact(" AND schedule.id = :id", scheduleId, false);
    }

    public OperationalImpact publishedTrip(UUID tripId) {
        return timetableImpact(" AND trip.id = :id", tripId, false);
    }

    private OperationalImpact timetableImpact(String condition, UUID id, boolean includeRoute) {
        var targets = read(condition, Map.of("id", id), includeRoute);
        var occurrences = new HashSet<OccurrenceImpact>();
        LocalDate today = LocalDate.now(serviceClock);
        targets.trips().forEach((trip, day) -> occurrences.add(new OccurrenceImpact(trip, day, today, null)));
        return targets.impact(occurrences);
    }

    public OperationalImpact disruption(Disruption disruption, Instant changedAt) {
        Instant start = disruption.getStartTime();
        Instant from = start != null && start.isAfter(changedAt) ? start : changedAt;

        var targets = switch (disruption.getScopeType()) {
            case LINE -> read(" AND line.id = :id", Map.of("id", disruption.getLine().getId()), true);
            case TRIPS -> read(" AND trip.id = :id", Map.of("id", disruption.getPlannedTrip().getId()),
                    false);
            case STOPS -> forStops(disruption.getStopIds());
            case PERIOD -> read("", Map.of(), true).withStops(new HashSet<>(activeStops("", Map.of())));
        };
        return targets.impact(disruptionDates(targets.trips(), from, disruption.getEndTime()));
    }

    private PublishedTargets forStops(List<UUID> stopIds) {
        var parameters = Map.of("ids", stopIds);
        return read("""
                 AND EXISTS (SELECT 1 FROM line_stops route WHERE route.line_id = line.id AND route.stop_id IN (:ids))
                """, parameters, false).withStops(new HashSet<>(activeStops(" AND id IN (:ids)", parameters)));
    }

    private List<UUID> activeStops(String condition, Map<String, ?> parameters) {
        return jdbc.queryForList("SELECT id FROM stops WHERE is_active" + condition, parameters, UUID.class);
    }

    private PublishedTargets read(String filter, Map<String, ?> parameters, boolean includeRoute) {
        String targets = "SELECT line.id AS line_id, trip.id AS trip_id, schedule.day_of_week "
                + PUBLISHED_TRIPS + filter;
        String stopJoin = includeRoute
                ? "LEFT JOIN line_stops visit ON visit.line_id = target.line_id"
                : "LEFT JOIN daily_occurrences visit ON visit.planned_trip_id = target.trip_id";
        return jdbc.query("""
                SELECT DISTINCT target.line_id, target.trip_id, target.day_of_week, stop.id AS stop_id
                FROM (%s) target
                %s
                LEFT JOIN stops stop ON stop.id = visit.stop_id AND stop.is_active
                """.formatted(targets, stopJoin), parameters, rows -> {
                    var lines = new HashSet<UUID>();
                    var stops = new HashSet<UUID>();
                    var trips = new HashMap<UUID, DayOfWeek>();
                    while (rows.next()) {
                        lines.add(rows.getObject("line_id", UUID.class));
                        UUID stopId = rows.getObject("stop_id", UUID.class);
                        if (stopId != null) {
                            stops.add(stopId);
                        }
                        UUID tripId = rows.getObject("trip_id", UUID.class);
                        if (tripId != null) {
                            trips.put(tripId, DayOfWeek.valueOf(rows.getString("day_of_week")));
                        }
                    }
                    return new PublishedTargets(lines, stops, trips);
                });
    }

    private Set<OccurrenceImpact> disruptionDates(Map<UUID, DayOfWeek> trips, Instant from, Instant through) {
        if (trips.isEmpty() || (through != null && through.isBefore(from))) {
            return Set.of();
        }
        Map<UUID, List<LocalTime>> times = jdbc.query("""
                SELECT planned_trip_id, expected_time
                FROM daily_occurrences
                WHERE planned_trip_id IN (:ids)
                ORDER BY planned_trip_id, sequence_number
                """, Map.of("ids", trips.keySet()), rows -> {
                    var byTrip = new HashMap<UUID, List<LocalTime>>();
                    while (rows.next()) {
                        UUID tripId = rows.getObject("planned_trip_id", UUID.class);
                        byTrip.computeIfAbsent(tripId, id -> new ArrayList<>())
                                .add(rows.getObject("expected_time", LocalTime.class));
                    }
                    return byTrip;
                });
        var occurrences = new HashSet<OccurrenceImpact>();
        times.forEach((trip, stops) -> ScheduledTripTimes.fromStopTimes(stops)
                .flatMap(timetable -> overlappingDates(trip, trips.get(trip), timetable, from, through))
                .ifPresent(occurrences::add));
        return occurrences;
    }

    private Optional<OccurrenceImpact> overlappingDates(UUID trip, DayOfWeek day, ScheduledTripTimes timetable,
                                                         Instant from, Instant through) {
        ZoneId zone = serviceClock.getZone();
        var weekday = java.time.DayOfWeek.valueOf(day.name());
        // A trip can already be in progress when the disruption starts.
        LocalDate first = from.atZone(zone).toLocalDate().minusDays(timetable.arrivalDayOffset())
                .with(TemporalAdjusters.nextOrSame(weekday));
        LocalDate last = through == null ? null : through.atZone(zone).toLocalDate()
                .with(TemporalAdjusters.previousOrSame(weekday));
        while (!timetable.onDate(first, zone).overlaps(from, through)) {
            if (last != null && !first.isBefore(last)) {
                return Optional.empty();
            }
            first = first.plusWeeks(1);
        }
        if (last != null) {
            while (!timetable.onDate(last, zone).overlaps(from, through)) {
                last = last.minusWeeks(1);
            }
        }
        return Optional.of(new OccurrenceImpact(trip, day, first, last));
    }

    private record PublishedTargets(Set<UUID> lines, Set<UUID> stops, Map<UUID, DayOfWeek> trips) {
        PublishedTargets withStops(Set<UUID> stopIds) {
            return new PublishedTargets(lines, stopIds, trips);
        }

        OperationalImpact impact(Set<OccurrenceImpact> occurrences) {
            return new OperationalImpact(lines, stops, trips.keySet(), occurrences);
        }
    }
}
