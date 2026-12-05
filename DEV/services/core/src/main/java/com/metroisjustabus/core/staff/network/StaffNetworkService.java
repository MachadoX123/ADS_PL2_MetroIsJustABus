package com.metroisjustabus.core.staff.network;

import com.metroisjustabus.core.domain.Direction;
import com.metroisjustabus.core.domain.Line;
import com.metroisjustabus.core.domain.LineRepository;
import com.metroisjustabus.core.domain.Stop;
import com.metroisjustabus.core.domain.StopRepository;
import com.metroisjustabus.core.dto.LineStopDto;
import com.metroisjustabus.core.exception.ResourceNotFoundException;
import com.metroisjustabus.core.staff.network.StaffNetworkDto.ConflictingTrip;
import com.metroisjustabus.core.staff.network.StaffNetworkDto.CreateLine;
import com.metroisjustabus.core.staff.network.StaffNetworkDto.CreateStop;
import com.metroisjustabus.core.staff.network.StaffNetworkDto.LineView;
import com.metroisjustabus.core.staff.network.StaffNetworkDto.StopView;
import com.metroisjustabus.core.staff.network.StaffNetworkDto.UpdateLine;
import com.metroisjustabus.core.staff.network.StaffNetworkDto.UpdateStop;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class StaffNetworkService {

    private final LineRepository lines;
    private final StopRepository stops;
    private final JdbcTemplate jdbc;

    public StaffNetworkService(LineRepository lines, StopRepository stops, JdbcTemplate jdbc) {
        this.lines = lines;
        this.stops = stops;
        this.jdbc = jdbc;
    }

    public List<LineView> listLines() {
        return lines.findAllByOrderByNameAscIdAsc().stream().map(LineView::from).toList();
    }

    @Transactional
    public LineView createLine(CreateLine request) {
        requireActiveStops(request.stopIds());
        var line = new Line(request.name().strip(), normalizeDescription(request.description()));
        line.setActive(!Boolean.FALSE.equals(request.isActive()));
        lines.saveAndFlush(line);
        insertLineStops(line.getId(), request.stopIds());
        return LineView.from(line);
    }

    @Transactional
    public LineView updateLine(UUID id, UpdateLine request) {
        Line line = lockLine(id);
        if (Boolean.TRUE.equals(request.isActive()) && !line.isActive()) {
            List<UUID> order = readLineStops(id).stream().map(LineStopDto::stopId).toList();
            requireActiveStops(order);
            requireTripsCompatible(id, order, Optional.empty());
        }
        if (request.name() != null) {
            line.setName(request.name().strip());
        }
        if (request.description() != null) {
            line.setDescription(normalizeDescription(request.description()));
        }
        if (request.isActive() != null) {
            line.setActive(request.isActive());
        }
        return LineView.from(line);
    }

    public List<LineStopDto> listLineStops(UUID lineId) {
        if (!lines.existsById(lineId)) {
            throw lineNotFound(lineId);
        }
        return readLineStops(lineId);
    }

    @Transactional
    public List<LineStopDto> replaceLineStops(UUID lineId, List<UUID> stopIds) {
        Line line = lockLine(lineId);
        requireActiveStops(stopIds);
        List<LineStopDto> previous = readLineStops(lineId);
        List<UUID> previousOrder = previous.stream().map(LineStopDto::stopId).toList();
        if (previousOrder.equals(stopIds)) {
            return previous;
        }
        if (line.isActive()) {
            requireTripsCompatible(lineId, stopIds, Optional.of(previousOrder));
        }
        // Delete the associations before assigning new positions to satisfy both unique constraints.
        jdbc.update("DELETE FROM line_stops WHERE line_id = ?", lineId);
        insertLineStops(lineId, stopIds);
        line.setUpdatedAt(Instant.now());
        return readLineStops(lineId);
    }

    public List<StopView> listStops() {
        return stops.findAllByOrderByNameAscIdAsc().stream().map(StopView::from).toList();
    }

    @Transactional
    public StopView createStop(CreateStop request) {
        var stop = new Stop(request.name().strip(), request.latitude().doubleValue(),
                request.longitude().doubleValue(), normalizeDescription(request.description()));
        stop.setActive(!Boolean.FALSE.equals(request.isActive()));
        return StopView.from(stops.save(stop));
    }

    @Transactional
    public StopView updateStop(UUID id, UpdateStop request) {
        Stop stop = stops.findAllByIdsForUpdate(List.of(id)).stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("STOP_NOT_FOUND", "Stop with id " + id + " not found"));
        // Route edits and line reactivation lock the same stops before publishing new memberships.
        if (Boolean.FALSE.equals(request.isActive()) && stops.existsByIdAndLineStopsLineIsActiveTrue(id)) {
            throw new StaffNetworkException(HttpStatus.CONFLICT, "STOP_IN_USE",
                    "Remove this stop from its active lines before deactivating it.");
        }
        if (request.name() != null) {
            stop.setName(request.name().strip());
        }
        if (request.description() != null) {
            stop.setDescription(normalizeDescription(request.description()));
        }
        if (request.latitude() != null) {
            stop.setLatitude(request.latitude().doubleValue());
        }
        if (request.longitude() != null) {
            stop.setLongitude(request.longitude().doubleValue());
        }
        if (request.isActive() != null) {
            stop.setActive(request.isActive());
        }
        return StopView.from(stop);
    }

    private Line lockLine(UUID id) {
        return lines.findByIdForUpdate(id).orElseThrow(() -> lineNotFound(id));
    }

    private static ResourceNotFoundException lineNotFound(UUID id) {
        return new ResourceNotFoundException("LINE_NOT_FOUND", "Line with id " + id + " not found");
    }

    private void requireActiveStops(List<UUID> stopIds) {
        if (stopIds.isEmpty()) {
            return;
        }
        if (new HashSet<>(stopIds).size() != stopIds.size()) {
            throw new StaffNetworkException(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_STOP_SEQUENCE",
                    "A stop can appear only once in the route.");
        }
        var lockedStops = stops.findAllByIdsForUpdate(stopIds);
        if (lockedStops.size() != stopIds.size() || lockedStops.stream().anyMatch(stop -> !stop.isActive())) {
            throw new StaffNetworkException(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_STOP_SEQUENCE",
                    "The route must contain only existing, active stops.");
        }
    }

    private List<LineStopDto> readLineStops(UUID lineId) {
        return jdbc.query("""
                SELECT stop.id, stop.name, route.sequence_number
                FROM line_stops route JOIN stops stop ON stop.id = route.stop_id
                WHERE route.line_id = ? ORDER BY route.sequence_number
                """, (row, index) -> new LineStopDto(row.getObject("id", UUID.class),
                row.getString("name"), row.getInt("sequence_number")), lineId);
    }

    private void insertLineStops(UUID lineId, List<UUID> stopIds) {
        List<Object[]> rows = new ArrayList<>(stopIds.size());
        for (int position = 0; position < stopIds.size(); position++) {
            rows.add(new Object[]{lineId, stopIds.get(position), position + 1});
        }
        jdbc.batchUpdate("INSERT INTO line_stops (line_id, stop_id, sequence_number) VALUES (?, ?, ?)", rows);
    }

    private void requireTripsCompatible(UUID lineId, List<UUID> proposed, Optional<List<UUID>> previous) {
        List<ConflictingTrip> conflicts = new ArrayList<>();
        for (var entry : stopsByActiveTrip(lineId).entrySet()) {
            ActiveTrip trip = entry.getKey();
            List<UUID> tripStops = entry.getValue();
            var served = new HashSet<>(tripStops);
            List<UUID> newOrder = proposed.stream().filter(served::contains).toList();
            boolean orderCompatible = previous
                    .map(order -> newOrder.equals(order.stream().filter(served::contains).toList()))
                    .orElseGet(() -> trip.canFollow(newOrder, tripStops));
            if (newOrder.size() != served.size() || !orderCompatible) {
                conflicts.add(trip.reference());
            }
        }
        if (!conflicts.isEmpty()) {
            throw new StaffNetworkException(HttpStatus.CONFLICT, "ROUTE_TRIP_CONFLICT",
                    "Adjust or deactivate the affected trips first.", conflicts);
        }
    }

    private Map<ActiveTrip, List<UUID>> stopsByActiveTrip(UUID lineId) {
        return jdbc.query("""
                SELECT trip.id, trip.trip_number, trip.direction, schedule.id AS schedule_id, visit.stop_id
                FROM planned_trips trip
                JOIN schedules schedule ON schedule.id = trip.schedule_id
                JOIN daily_occurrences visit ON visit.planned_trip_id = trip.id
                WHERE schedule.line_id = ? AND schedule.is_active = TRUE
                ORDER BY trip.trip_number, trip.id, visit.sequence_number
                """, rows -> {
            Map<ActiveTrip, List<UUID>> servedStops = new LinkedHashMap<>();
            while (rows.next()) {
                var reference = new ConflictingTrip(rows.getObject("id", UUID.class),
                        rows.getObject("schedule_id", UUID.class), rows.getString("trip_number"));
                var trip = new ActiveTrip(reference, Direction.valueOf(rows.getString("direction")));
                servedStops.computeIfAbsent(trip, key -> new ArrayList<>()).add(rows.getObject("stop_id", UUID.class));
            }
            return servedStops;
        }, lineId);
    }

    private static String normalizeDescription(String description) {
        return description == null || description.isBlank() ? null : description.strip();
    }

    private record ActiveTrip(ConflictingTrip reference, Direction direction) {
        boolean canFollow(List<UUID> route, List<UUID> tripStops) {
            return switch (direction) {
                case OUTBOUND -> route.equals(tripStops);
                // The seed data also contains inbound trips recorded in the forward order.
                case INBOUND -> route.reversed().equals(tripStops) || route.equals(tripStops);
                case CIRCULAR -> isRotation(route, tripStops) || isRotation(route.reversed(), tripStops);
            };
        }

        private static boolean isRotation(List<UUID> route, List<UUID> tripStops) {
            List<UUID> loop = new ArrayList<>(route);
            loop.addAll(route);
            return route.size() == tripStops.size() && Collections.indexOfSubList(loop, tripStops) >= 0;
        }
    }
}
