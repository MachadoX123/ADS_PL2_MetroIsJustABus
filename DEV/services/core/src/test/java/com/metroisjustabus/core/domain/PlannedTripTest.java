package com.metroisjustabus.core.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for PlannedTrip domain entity.
 * 
 * Traceability:
 * - RF-004, RF-006: PlannedTrip supports schedule hierarchy
 * - TASK-NET-11: Verifiable completion condition
 */
class PlannedTripTest {

    @Test
    @DisplayName("PlannedTrip entity initializes with default values (RF-004)")
    void plannedTrip_initializesWithDefaultValues() {
        PlannedTrip plannedTrip = new PlannedTrip();
        
        assertThat(plannedTrip.getId()).isNull();
        assertThat(plannedTrip.getSchedule()).isNull();
        assertThat(plannedTrip.getTripNumber()).isNull();
        assertThat(plannedTrip.getCapacity()).isEqualTo(0);
        assertThat(plannedTrip.getDirection()).isEqualTo(Direction.OUTBOUND);
        assertThat(plannedTrip.getDailyOccurrences()).isNotNull().isEmpty();
    }

    @Test
    @DisplayName("PlannedTrip entity constructor sets all fields correctly (RF-004)")
    void plannedTrip_constructorSetsAllFields() {
        Schedule schedule = new Schedule(new Line("Test", "Test"), "Test", DayOfWeek.MONDAY, OperationalCondition.NORMAL);
        String tripNumber = "001";
        int capacity = 100;
        Direction direction = Direction.INBOUND;
        
        PlannedTrip plannedTrip = new PlannedTrip(schedule, tripNumber, capacity, direction);
        
        assertThat(plannedTrip.getSchedule()).isEqualTo(schedule);
        assertThat(plannedTrip.getTripNumber()).isEqualTo(tripNumber);
        assertThat(plannedTrip.getCapacity()).isEqualTo(capacity);
        assertThat(plannedTrip.getDirection()).isEqualTo(direction);
        assertThat(plannedTrip.getCreatedAt()).isNotNull();
        assertThat(plannedTrip.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("PlannedTrip entity supports all directions (RF-004)")
    void plannedTrip_supportsAllDirections() {
        Schedule schedule = new Schedule(new Line("Test", "Test"), "Test", DayOfWeek.MONDAY, OperationalCondition.NORMAL);
        
        for (Direction direction : Direction.values()) {
            PlannedTrip plannedTrip = new PlannedTrip(schedule, "001", 50, direction);
            assertThat(plannedTrip.getDirection()).isEqualTo(direction);
        }
    }

    @Test
    @DisplayName("PlannedTrip entity setters update fields correctly (RF-004)")
    void plannedTrip_settersUpdateFields() {
        PlannedTrip plannedTrip = new PlannedTrip();
        Schedule schedule = new Schedule(new Line("Test", "Test"), "Test", DayOfWeek.MONDAY, OperationalCondition.NORMAL);
        String tripNumber = "002";
        int capacity = 75;
        Direction direction = Direction.CIRCULAR;
        Instant now = Instant.now();
        
        plannedTrip.setSchedule(schedule);
        plannedTrip.setTripNumber(tripNumber);
        plannedTrip.setCapacity(capacity);
        plannedTrip.setDirection(direction);
        plannedTrip.setCreatedAt(now);
        plannedTrip.setUpdatedAt(now);
        
        assertThat(plannedTrip.getSchedule()).isEqualTo(schedule);
        assertThat(plannedTrip.getTripNumber()).isEqualTo(tripNumber);
        assertThat(plannedTrip.getCapacity()).isEqualTo(capacity);
        assertThat(plannedTrip.getDirection()).isEqualTo(direction);
        assertThat(plannedTrip.getCreatedAt()).isEqualTo(now);
        assertThat(plannedTrip.getUpdatedAt()).isEqualTo(now);
    }

    @Test
    @DisplayName("PlannedTrip entity pre-persist sets timestamps (RF-004)")
    void plannedTrip_prePersistSetsTimestamps() {
        PlannedTrip plannedTrip = new PlannedTrip(
            new Schedule(new Line("Test", "Test"), "Test", DayOfWeek.MONDAY, OperationalCondition.NORMAL),
            "001", 50, Direction.OUTBOUND);
        // Simulate pre-persist
        plannedTrip.onCreate();
        
        assertThat(plannedTrip.getCreatedAt()).isNotNull();
        assertThat(plannedTrip.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("PlannedTrip entity adds and removes daily occurrences correctly (RF-006)")
    void plannedTrip_addsAndRemovesDailyOccurrences() {
        PlannedTrip plannedTrip = new PlannedTrip(
            new Schedule(new Line("Test", "Test"), "Test", DayOfWeek.MONDAY, OperationalCondition.NORMAL),
            "001", 50, Direction.OUTBOUND);
        DailyOccurrence dailyOccurrence = new DailyOccurrence(plannedTrip, new Stop("Test", 0.0, 0.0, "Test"), java.sql.Time.valueOf("08:00:00"), 1);
        
        assertThat(plannedTrip.getDailyOccurrences()).isEmpty();
        
        plannedTrip.addDailyOccurrence(dailyOccurrence);
        assertThat(plannedTrip.getDailyOccurrences()).hasSize(1);
        
        plannedTrip.removeDailyOccurrence(dailyOccurrence);
        assertThat(plannedTrip.getDailyOccurrences()).isEmpty();
    }
}
