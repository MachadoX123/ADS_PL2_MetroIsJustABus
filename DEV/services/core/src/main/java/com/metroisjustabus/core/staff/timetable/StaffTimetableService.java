package com.metroisjustabus.core.staff.timetable;

import com.metroisjustabus.core.domain.Direction;
import com.metroisjustabus.core.domain.Line;
import com.metroisjustabus.core.domain.LineRepository;
import com.metroisjustabus.core.domain.PlannedTrip;
import com.metroisjustabus.core.domain.PlannedTripRepository;
import com.metroisjustabus.core.domain.Schedule;
import com.metroisjustabus.core.domain.ScheduleRepository;
import com.metroisjustabus.core.domain.Stop;
import com.metroisjustabus.core.domain.StopRepository;
import com.metroisjustabus.core.domain.TripStopOrder;
import com.metroisjustabus.core.event.OperationalEventPublisher;
import com.metroisjustabus.core.event.OperationalImpactResolver;
import com.metroisjustabus.core.exception.ResourceNotFoundException;
import com.metroisjustabus.core.staff.timetable.StaffTimetableDto.CreateSchedule;
import com.metroisjustabus.core.staff.timetable.StaffTimetableDto.CreateTrip;
import com.metroisjustabus.core.staff.timetable.StaffTimetableDto.ScheduleView;
import com.metroisjustabus.core.staff.timetable.StaffTimetableDto.StopTime;
import com.metroisjustabus.core.staff.timetable.StaffTimetableDto.TripReference;
import com.metroisjustabus.core.staff.timetable.StaffTimetableDto.TripView;
import com.metroisjustabus.core.staff.timetable.StaffTimetableDto.UpdateSchedule;
import com.metroisjustabus.core.staff.timetable.StaffTimetableDto.UpdateTrip;
import java.sql.Time;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class StaffTimetableService {

    private final LineRepository lines;
    private final ScheduleRepository schedules;
    private final PlannedTripRepository trips;
    private final StopRepository stops;
    private final JdbcTemplate jdbc;
    private final OperationalImpactResolver affected;
    private final OperationalEventPublisher events;

    public StaffTimetableService(LineRepository lines, ScheduleRepository schedules, PlannedTripRepository trips,
                                 StopRepository stops, JdbcTemplate jdbc, OperationalImpactResolver affected,
                                 OperationalEventPublisher events) {
        this.lines = lines;
        this.schedules = schedules;
        this.trips = trips;
        this.stops = stops;
        this.jdbc = jdbc;
        this.affected = affected;
        this.events = events;
    }

    public List<ScheduleView> listSchedules(UUID lineId) {
        if (!lines.existsById(lineId)) {
            throw lineNotFound(lineId);
        }
        return schedules.findByLineIdOrderByNameAscIdAsc(lineId).stream().map(ScheduleView::from).toList();
    }

    public List<TripReference> listLineTrips(UUID lineId) {
        if (!lines.existsById(lineId)) {
            throw lineNotFound(lineId);
        }
        return trips.findAllByLineId(lineId).stream().map(TripReference::from).toList();
    }

    @Transactional
    public ScheduleView createSchedule(UUID lineId, CreateSchedule request) {
        lockLine(lineId);
        String name = request.name().strip();
        boolean active = !Boolean.FALSE.equals(request.isActive());
        UUID id = jdbc.queryForObject("""
                INSERT INTO schedules (line_id, name, day_of_week, operational_condition, is_active)
                VALUES (?, ?, CAST(? AS day_of_week_enum), CAST(? AS operational_condition_enum), ?)
                RETURNING id
                """, UUID.class, lineId, name, request.dayOfWeek().name(), request.operationalCondition().name(), active);
        events.scheduleChanged(id, affected.publishedSchedule(id), "Schedule added: " + name);
        return new ScheduleView(id, lineId, name, request.dayOfWeek(), request.operationalCondition(), active);
    }

    @Transactional
    public ScheduleView updateSchedule(UUID lineId, UUID id, UpdateSchedule request) {
        Line line = lockLine(lineId);
        Schedule schedule = requireSchedule(lineId, id);
        var current = ScheduleView.from(schedule);
        var updated = new ScheduleView(id, lineId,
                request.name() == null ? current.name() : request.name().strip(),
                Objects.requireNonNullElse(request.dayOfWeek(), current.dayOfWeek()),
                Objects.requireNonNullElse(request.operationalCondition(), current.operationalCondition()),
                Objects.requireNonNullElse(request.isActive(), current.isActive()));

        if (updated.isActive() && !current.isActive()) {
            List<UUID> route = lockActiveRouteStops(line);
            for (PlannedTrip trip : schedule.getPlannedTrips()) {
                if (trip.isActive()) {
                    validateStopOrder(route, stopIds(TripView.from(trip).stopTimes()), trip.getDirection(), true);
                }
            }
        }
        if (!updated.equals(current)) {
            var before = affected.publishedSchedule(id);
            jdbc.update("""
                    UPDATE schedules SET name = ?, day_of_week = CAST(? AS day_of_week_enum),
                        operational_condition = CAST(? AS operational_condition_enum), is_active = ?
                    WHERE id = ?
                    """, updated.name(), updated.dayOfWeek().name(), updated.operationalCondition().name(),
                    updated.isActive(), id);
            events.scheduleChanged(id, before.union(affected.publishedSchedule(id)), "Schedule changed: " + updated.name());
        }
        return updated;
    }

    public List<TripView> listTrips(UUID lineId, UUID scheduleId) {
        requireSchedule(lineId, scheduleId);
        return trips.findByScheduleIdOrderByTripNumberAsc(scheduleId).stream().map(TripView::from).toList();
    }

    @Transactional
    public TripView createTrip(UUID lineId, UUID scheduleId, CreateTrip request) {
        Line line = lockLine(lineId);
        requireSchedule(lineId, scheduleId);
        validateStopOrder(lockActiveRouteStops(line), stopIds(request.stopTimes()), request.direction(), false);
        String number = request.tripNumber().strip();
        boolean active = !Boolean.FALSE.equals(request.isActive());
        UUID id = jdbc.queryForObject("""
                INSERT INTO planned_trips (schedule_id, trip_number, direction, capacity, is_active)
                VALUES (?, ?, CAST(? AS direction_enum), ?, ?) RETURNING id
                """, UUID.class, scheduleId, number, request.direction().name(), request.capacity(), active);
        storeStopTimes(id, List.of(), request.stopTimes());
        events.scheduleChanged(id, affected.publishedTrip(id), "Planned trip added: " + number);
        return new TripView(id, scheduleId, number, request.direction(), request.capacity(), active, request.stopTimes());
    }

    @Transactional
    public TripView updateTrip(UUID lineId, UUID scheduleId, UUID id, UpdateTrip request) {
        Line line = lockLine(lineId);
        requireSchedule(lineId, scheduleId);
        var current = trips.findByIdAndScheduleId(id, scheduleId).map(TripView::from)
                .orElseThrow(() -> new ResourceNotFoundException("PLANNED_TRIP_NOT_FOUND", "Planned trip was not found."));
        String number = request.tripNumber() == null ? current.tripNumber() : request.tripNumber().strip();
        Direction direction = Objects.requireNonNullElse(request.direction(), current.direction());
        boolean active = Objects.requireNonNullElse(request.isActive(), current.isActive());
        List<StopTime> times = Objects.requireNonNullElse(request.stopTimes(), current.stopTimes());
        boolean directionChanged = direction != current.direction();
        boolean timesChanged = !times.equals(current.stopTimes());
        if (timesChanged || directionChanged || (active && !current.isActive())) {
            List<UUID> visits = stopIds(times);
            boolean unchangedOrder = !directionChanged && visits.equals(stopIds(current.stopTimes()));
            validateStopOrder(lockActiveRouteStops(line), visits, direction, unchangedOrder);
        }
        if (!number.equals(current.tripNumber()) || directionChanged || active != current.isActive() || timesChanged) {
            var before = affected.publishedTrip(id);
            // Capacity can be edited concurrently through its own operation.
            int capacity = jdbc.queryForObject("""
                    UPDATE planned_trips SET trip_number = ?, direction = CAST(? AS direction_enum), is_active = ?
                    WHERE id = ? RETURNING capacity
                    """, Integer.class, number, direction.name(), active, id);
            if (timesChanged) {
                storeStopTimes(id, current.stopTimes(), times);
            }
            events.scheduleChanged(id, before.union(affected.publishedTrip(id)), "Planned trip changed: " + number);
            return new TripView(id, scheduleId, number, direction, capacity, active, times);
        }
        return current;
    }

    private Schedule requireSchedule(UUID lineId, UUID scheduleId) {
        return schedules.findByIdAndLineId(scheduleId, lineId).orElseThrow(() ->
                new ResourceNotFoundException("SCHEDULE_NOT_FOUND", "Schedule was not found on this line."));
    }

    private Line lockLine(UUID id) {
        return lines.findByIdForUpdate(id).orElseThrow(() -> lineNotFound(id));
    }

    private static ResourceNotFoundException lineNotFound(UUID id) {
        return new ResourceNotFoundException("LINE_NOT_FOUND", "Line with id " + id + " not found");
    }

    private List<UUID> lockActiveRouteStops(Line line) {
        var route = line.getStops().stream().map(stop -> stop.getStop().getId()).toList();
        if (route.isEmpty()) {
            return route;
        }
        Set<UUID> active = stops.findAllByIdsForUpdate(route).stream()
                .filter(Stop::isActive).map(Stop::getId).collect(Collectors.toSet());
        return route.stream().filter(active::contains).toList();
    }

    private static List<UUID> stopIds(List<StopTime> times) {
        return times.stream().map(StopTime::stopId).toList();
    }

    private static void validateStopOrder(List<UUID> route, List<UUID> visits, Direction direction,
                                          boolean allowLegacyInbound) {
        if (!TripStopOrder.matches(route, visits, direction, allowLegacyInbound)) {
            throw new InvalidStopTimesException();
        }
    }

    private void storeStopTimes(UUID tripId, List<StopTime> previous, List<StopTime> times) {
        if (stopIds(previous).equals(stopIds(times))) {
            List<Object[]> changes = new ArrayList<>();
            for (int i = 0; i < times.size(); i++) {
                StopTime visit = times.get(i);
                if (!visit.equals(previous.get(i))) {
                    changes.add(new Object[]{Time.valueOf(visit.expectedTime()), tripId, visit.stopId()});
                }
            }
            jdbc.batchUpdate("""
                    UPDATE daily_occurrences SET expected_time = ? WHERE planned_trip_id = ? AND stop_id = ?
                    """, changes);
            return;
        }
        // Free the positions before inserting the new order under the unique sequence constraint.
        jdbc.update("DELETE FROM daily_occurrences WHERE planned_trip_id = ?", tripId);
        List<Object[]> visits = new ArrayList<>(times.size());
        for (int position = 0; position < times.size(); position++) {
            StopTime time = times.get(position);
            visits.add(new Object[]{tripId, time.stopId(), Time.valueOf(time.expectedTime()), position + 1});
        }
        jdbc.batchUpdate("""
                INSERT INTO daily_occurrences (planned_trip_id, stop_id, expected_time, sequence_number)
                VALUES (?, ?, ?, ?)
                """, visits);
    }

    static final class InvalidStopTimesException extends RuntimeException {
        InvalidStopTimesException() {
            super("Use distinct active stops from the line in the order of the trip direction.");
        }
    }
}
