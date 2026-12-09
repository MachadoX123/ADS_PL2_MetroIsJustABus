package com.metroisjustabus.core.service;

import com.metroisjustabus.core.domain.LineRepository;
import com.metroisjustabus.core.domain.TripOccupancyStatus;
import com.metroisjustabus.core.dto.TripOccupancyDto.StaffTrip;
import com.metroisjustabus.core.exception.ResourceNotFoundException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TripOccupancyQueryService {

    private final JdbcTemplate jdbc;
    private final LineRepository lines;

    public TripOccupancyQueryService(JdbcTemplate jdbc, LineRepository lines) {
        this.jdbc = jdbc;
        this.lines = lines;
    }

    @Transactional(readOnly = true)
    public List<StaffTrip> findByLineAndDate(UUID lineId, LocalDate serviceDate) {
        lines.findByIdAndIsActiveTrue(lineId).orElseThrow(() ->
                new ResourceNotFoundException("LINE_NOT_FOUND", "Line with id " + lineId + " not found"));
        return jdbc.query("""
                SELECT trip.id AS trip_id, trip.capacity, occurrence.id AS occurrence_id,
                       (SELECT COUNT(*) FROM trip_occupancy_validations AS validation
                        WHERE validation.occurrence_id = occurrence.id) AS occupancy
                FROM planned_trips AS trip
                JOIN schedules AS schedule ON schedule.id = trip.schedule_id
                LEFT JOIN trip_occurrences AS occurrence
                  ON occurrence.planned_trip_id = trip.id AND occurrence.service_date = ?
                WHERE schedule.line_id = ? AND schedule.is_active AND trip.is_active
                ORDER BY trip.id
                """, (row, index) -> {
            UUID tripId = row.getObject("trip_id", UUID.class);
            UUID occurrenceId = row.getObject("occurrence_id", UUID.class);
            int capacity = row.getInt("capacity");
            Integer configuredCapacity = capacity > 0 ? capacity : null;
            if (occurrenceId == null) {
                return new StaffTrip(tripId, configuredCapacity, null, null, null);
            }

            long occupancy = row.getLong("occupancy");
            if (configuredCapacity == null) {
                return new StaffTrip(tripId, null, null, null, occupancy);
            }
            TripOccupancyStatus status = new TripOccupancyStatus(occurrenceId, capacity, occupancy);
            int availableSeats = (int) Math.max(0L, capacity - occupancy);
            return new StaffTrip(tripId, capacity, availableSeats, status.full(), occupancy);
        }, serviceDate, lineId);
    }
}
