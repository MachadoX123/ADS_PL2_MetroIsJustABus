package com.metroisjustabus.core.service;

import com.metroisjustabus.core.domain.TripOccurrence;
import com.metroisjustabus.core.domain.TripOccupancyStatus;
import com.metroisjustabus.core.event.OperationalEventPublisher;
import com.metroisjustabus.core.exception.ResourceNotFoundException;
import com.metroisjustabus.core.exception.ValidationOccurrenceConflictException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TripOccupancyService {

    private final JdbcTemplate jdbc;
    private final ZoneId serviceZone;
    private final OperationalEventPublisher eventPublisher;

    public TripOccupancyService(JdbcTemplate jdbc, Clock serviceClock, OperationalEventPublisher eventPublisher) {
        this.jdbc = jdbc;
        this.serviceZone = serviceClock.getZone();
        this.eventPublisher = eventPublisher;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ScheduledOccurrence resolveScheduledOccurrence(UUID plannedTripId, LocalDate serviceDate) {
        Objects.requireNonNull(plannedTripId, "plannedTripId");
        Objects.requireNonNull(serviceDate, "serviceDate");

        Boolean scheduled = jdbc.query("""
                SELECT line.is_active AND schedule.is_active AND trip.is_active
                       AND schedule.day_of_week = CAST(? AS day_of_week_enum) AS scheduled
                FROM planned_trips AS trip
                JOIN schedules AS schedule ON schedule.id = trip.schedule_id
                JOIN lines AS line ON line.id = schedule.line_id
                WHERE trip.id = ?
                FOR SHARE OF trip, schedule, line
                """, rows -> {
                    if (rows.next()) {
                        return rows.getBoolean("scheduled");
                    }
                    return null;
                }, serviceDate.getDayOfWeek().name(), plannedTripId);
        if (scheduled == null) {
            throw new ResourceNotFoundException("PLANNED_TRIP_NOT_FOUND", "Planned trip was not found");
        }
        if (!scheduled) {
            throw new ResourceNotFoundException("TRIP_NOT_SCHEDULED", "Planned trip does not run on the service date");
        }

        List<LocalTime> stopTimes = jdbc.query("""
                SELECT expected_time FROM daily_occurrences
                WHERE planned_trip_id = ?
                ORDER BY sequence_number
                """, (row, index) -> row.getObject("expected_time", LocalTime.class), plannedTripId);
        if (stopTimes.isEmpty()) {
            throw missingTimetable();
        }

        LocalDate lastStopDate = serviceDate;
        LocalTime previous = stopTimes.getFirst();
        for (LocalTime time : stopTimes.subList(1, stopTimes.size())) {
            if (time.isBefore(previous)) {
                lastStopDate = lastStopDate.plusDays(1);
            }
            previous = time;
        }
        Instant departure = serviceDate.atTime(stopTimes.getFirst()).atZone(serviceZone).toInstant();
        Instant arrival = lastStopDate.atTime(stopTimes.getLast()).atZone(serviceZone).toInstant();
        if (arrival.isBefore(departure)) {
            throw missingTimetable();
        }
        return new ScheduledOccurrence(resolveOrCreateOccurrence(plannedTripId, serviceDate), departure, arrival);
    }

    public record ScheduledOccurrence(TripOccurrence occurrence, Instant scheduledDeparture, Instant scheduledArrival) {}

    private static ResourceNotFoundException missingTimetable() {
        return new ResourceNotFoundException("TRIP_NOT_SCHEDULED", "Planned trip has no usable stop timetable");
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TripOccurrence resolveOrCreateOccurrence(UUID plannedTripId, LocalDate serviceDate) {
        Objects.requireNonNull(plannedTripId, "plannedTripId");
        Objects.requireNonNull(serviceDate, "serviceDate");

        jdbc.update("""
                INSERT INTO trip_occurrences (planned_trip_id, service_date)
                SELECT id, ? FROM planned_trips WHERE id = ?
                ON CONFLICT (planned_trip_id, service_date) DO NOTHING
                """, serviceDate, plannedTripId);

        // A concurrent insert may have won. In READ COMMITTED this statement sees the committed row.
        TripOccurrence occurrence = jdbc.query("""
                SELECT id, planned_trip_id, service_date FROM trip_occurrences
                WHERE planned_trip_id = ? AND service_date = ?
                """, rows -> rows.next() ? new TripOccurrence(
                rows.getObject("id", UUID.class),
                rows.getObject("planned_trip_id", UUID.class),
                rows.getObject("service_date", LocalDate.class)) : null, plannedTripId, serviceDate);
        if (occurrence == null) {
            throw new ResourceNotFoundException("PLANNED_TRIP_NOT_FOUND", "Planned trip was not found");
        }
        return occurrence;
    }

    /** Returns whether this call inserted the accepted validation. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public boolean recordAcceptedValidation(UUID occurrenceId, UUID validationId) {
        Objects.requireNonNull(occurrenceId, "occurrenceId");
        Objects.requireNonNull(validationId, "validationId");

        int inserted = jdbc.update("""
                INSERT INTO trip_occupancy_validations (id, occurrence_id)
                SELECT ?, id FROM trip_occurrences WHERE id = ?
                ON CONFLICT (id) DO NOTHING
                """, validationId, occurrenceId);
        if (inserted == 1) {
            publishOccupancyAlertIfNeeded(occurrenceId);
            return true;
        }

        UUID recordedOccurrence = jdbc.query("""
                SELECT occurrence_id FROM trip_occupancy_validations WHERE id = ?
                """, rows -> rows.next() ? rows.getObject("occurrence_id", UUID.class) : null, validationId);
        if (occurrenceId.equals(recordedOccurrence)) {
            return false;
        }
        if (recordedOccurrence == null || !Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM trip_occurrences WHERE id = ?)", Boolean.class, occurrenceId))) {
            throw occurrenceNotFound();
        }
        throw new ValidationOccurrenceConflictException(validationId);
    }

    @Transactional(readOnly = true)
    public long getOccupancy(UUID occurrenceId) {
        return getOccupancyStatus(occurrenceId).occupancy();
    }

    @Transactional(readOnly = true)
    public TripOccupancyStatus getOccupancyStatus(UUID occurrenceId) {
        Objects.requireNonNull(occurrenceId, "occurrenceId");

        TripOccupancyStatus status = jdbc.query("""
                SELECT trip.capacity,
                       (SELECT COUNT(*) FROM trip_occupancy_validations AS validation
                        WHERE validation.occurrence_id = occurrence.id) AS occupancy
                FROM trip_occurrences AS occurrence
                JOIN planned_trips AS trip ON trip.id = occurrence.planned_trip_id
                WHERE occurrence.id = ?
                """, rows -> rows.next() ? new TripOccupancyStatus(
                occurrenceId, rows.getInt("capacity"), rows.getLong("occupancy")) : null, occurrenceId);
        if (status == null) {
            throw occurrenceNotFound();
        }
        return status;
    }

    private static ResourceNotFoundException occurrenceNotFound() {
        return new ResourceNotFoundException("TRIP_OCCURRENCE_NOT_FOUND", "Trip occurrence was not found");
    }

    /**
     * Publishes an OccupancyChanged event when occupancy reaches HIGH (>=80%) or FULL (RF-044, Could).
     */
    private void publishOccupancyAlertIfNeeded(UUID occurrenceId) {
        try {
            TripOccupancyStatus status = getOccupancyStatus(occurrenceId);
            if (status.full()) {
                UUID tripId = jdbc.queryForObject(
                    "SELECT planned_trip_id FROM trip_occurrences WHERE id = ?", UUID.class, occurrenceId);
                UUID lineId = jdbc.queryForObject(
                    "SELECT s.line_id FROM planned_trips t JOIN schedules s ON s.id = t.schedule_id WHERE t.id = ?",
                    UUID.class, tripId);
                eventPublisher.publishOccupancyChanged(tripId, lineId,
                    "FULL: occupancy " + status.occupancy() + "/" + status.capacity());
            } else if (status.capacity() > 0 && status.occupancy() * 10 >= status.capacity() * 8) {
                UUID tripId = jdbc.queryForObject(
                    "SELECT planned_trip_id FROM trip_occurrences WHERE id = ?", UUID.class, occurrenceId);
                UUID lineId = jdbc.queryForObject(
                    "SELECT s.line_id FROM planned_trips t JOIN schedules s ON s.id = t.schedule_id WHERE t.id = ?",
                    UUID.class, tripId);
                eventPublisher.publishOccupancyChanged(tripId, lineId,
                    "HIGH: occupancy " + status.occupancy() + "/" + status.capacity());
            }
        } catch (Exception e) {
            // Occupancy alert is best-effort; never block validation recording
        }
    }
}
