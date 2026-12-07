package com.metroisjustabus.core.event;

import com.metroisjustabus.core.domain.DayOfWeek;
import com.metroisjustabus.core.domain.Disruption;
import com.metroisjustabus.core.event.OperationalImpact.OccurrenceImpact;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class OperationalImpactResolver {

    private static final ZoneId SERVICE_ZONE = ZoneId.of("Europe/Lisbon");
    private static final String PUBLISHED_TRIPS = """
            FROM lines line
            LEFT JOIN schedules schedule ON schedule.line_id = line.id AND schedule.is_active
            LEFT JOIN planned_trips trip ON trip.schedule_id = schedule.id AND trip.is_active
            WHERE line.is_active
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public OperationalImpactResolver(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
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
        return read(condition, Map.of("id", id), includeRoute, LocalDate.now(SERVICE_ZONE), null);
    }

    public OperationalImpact disruption(Disruption disruption, Instant changedAt) {
        LocalDate today = serviceDate(changedAt);
        Instant start = disruption.getStartTime();
        Instant end = disruption.getEndTime();
        LocalDate from = start != null && start.isAfter(changedAt) ? serviceDate(start) : today;
        LocalDate through = end == null ? null : serviceDate(end);

        return switch (disruption.getScopeType()) {
            case LINE -> read(" AND line.id = :id", Map.of("id", disruption.getLine().getId()), true, from, through);
            case TRIPS -> read(" AND trip.id = :id", Map.of("id", disruption.getPlannedTrip().getId()),
                    false, from, through);
            case STOPS -> forStops(disruption.getStopIds(), from, through);
            case PERIOD -> read("", Map.of(), true, from, through).union(
                    new OperationalImpact(Set.of(), new HashSet<>(activeStops("", Map.of())),
                            Set.of()));
        };
    }

    private OperationalImpact forStops(List<UUID> stopIds, LocalDate from, LocalDate through) {
        var parameters = Map.of("ids", stopIds);
        var impact = read("""
                 AND EXISTS (SELECT 1 FROM line_stops route WHERE route.line_id = line.id AND route.stop_id IN (:ids))
                """, parameters, false, from, through);
        return new OperationalImpact(impact.lineIds(),
                new HashSet<>(activeStops(" AND id IN (:ids)", parameters)), impact.occurrenceImpact());
    }

    private List<UUID> activeStops(String condition, Map<String, ?> parameters) {
        return jdbc.queryForList("SELECT id FROM stops WHERE is_active" + condition, parameters, UUID.class);
    }

    private OperationalImpact read(String filter, Map<String, ?> parameters, boolean includeRoute,
                                   LocalDate from, LocalDate through) {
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
                    var occurrences = new HashSet<OccurrenceImpact>();
                    while (rows.next()) {
                        lines.add(rows.getObject("line_id", UUID.class));
                        UUID stopId = rows.getObject("stop_id", UUID.class);
                        if (stopId != null) {
                            stops.add(stopId);
                        }
                        UUID tripId = rows.getObject("trip_id", UUID.class);
                        if (tripId != null) {
                            occurrences.add(new OccurrenceImpact(tripId,
                                    DayOfWeek.valueOf(rows.getString("day_of_week")), from, through));
                        }
                    }
                    return new OperationalImpact(lines, stops, occurrences);
                });
    }

    private static LocalDate serviceDate(Instant instant) {
        return instant.atZone(SERVICE_ZONE).toLocalDate();
    }
}
