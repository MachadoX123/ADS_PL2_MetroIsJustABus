package com.metroisjustabus.core.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for Schedule domain entity.
 * 
 * Traceability:
 * - RF-004, RF-005, RF-006: Schedule supports hierarchy and variation
 * - TASK-NET-10: Verifiable completion condition
 */
class ScheduleTest {

    @Test
    @DisplayName("Schedule entity initializes with default values (RF-004)")
    void schedule_initializesWithDefaultValues() {
        Schedule schedule = new Schedule();
        
        assertThat(schedule.getId()).isNull();
        assertThat(schedule.getLine()).isNull();
        assertThat(schedule.getName()).isNull();
        assertThat(schedule.getDayOfWeek()).isNull();
        assertThat(schedule.getOperationalCondition()).isEqualTo(OperationalCondition.NORMAL);
        assertThat(schedule.isActive()).isTrue();
        assertThat(schedule.getPlannedTrips()).isNotNull().isEmpty();
    }

    @Test
    @DisplayName("Schedule entity constructor sets all fields correctly (RF-004)")
    void schedule_constructorSetsAllFields() {
        Line line = new Line("Test Line", "Test");
        String name = "Morning Schedule";
        DayOfWeek dayOfWeek = DayOfWeek.MONDAY;
        OperationalCondition condition = OperationalCondition.WEEKEND;
        
        Schedule schedule = new Schedule(line, name, dayOfWeek, condition);
        
        assertThat(schedule.getLine()).isEqualTo(line);
        assertThat(schedule.getName()).isEqualTo(name);
        assertThat(schedule.getDayOfWeek()).isEqualTo(dayOfWeek);
        assertThat(schedule.getOperationalCondition()).isEqualTo(condition);
        assertThat(schedule.isActive()).isTrue();
        assertThat(schedule.getCreatedAt()).isNotNull();
        assertThat(schedule.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("Schedule entity supports all days of week (RF-005)")
    void schedule_supportsAllDaysOfWeek() {
        Line line = new Line("Test", "Test");
        
        for (DayOfWeek day : DayOfWeek.values()) {
            Schedule schedule = new Schedule(line, "Test", day, OperationalCondition.NORMAL);
            assertThat(schedule.getDayOfWeek()).isEqualTo(day);
        }
    }

    @Test
    @DisplayName("Schedule entity supports all operational conditions (RF-005)")
    void schedule_supportsAllOperationalConditions() {
        Line line = new Line("Test", "Test");
        
        for (OperationalCondition condition : OperationalCondition.values()) {
            Schedule schedule = new Schedule(line, "Test", DayOfWeek.MONDAY, condition);
            assertThat(schedule.getOperationalCondition()).isEqualTo(condition);
        }
    }

    @Test
    @DisplayName("Schedule entity setters update fields correctly (RF-004)")
    void schedule_settersUpdateFields() {
        Schedule schedule = new Schedule();
        Line line = new Line("Test", "Test");
        String name = "Updated Schedule";
        DayOfWeek dayOfWeek = DayOfWeek.TUESDAY;
        OperationalCondition condition = OperationalCondition.HOLIDAY;
        boolean isActive = false;
        Instant now = Instant.now();
        
        schedule.setLine(line);
        schedule.setName(name);
        schedule.setDayOfWeek(dayOfWeek);
        schedule.setOperationalCondition(condition);
        schedule.setActive(isActive);
        schedule.setCreatedAt(now);
        schedule.setUpdatedAt(now);
        
        assertThat(schedule.getLine()).isEqualTo(line);
        assertThat(schedule.getName()).isEqualTo(name);
        assertThat(schedule.getDayOfWeek()).isEqualTo(dayOfWeek);
        assertThat(schedule.getOperationalCondition()).isEqualTo(condition);
        assertThat(schedule.isActive()).isEqualTo(isActive);
        assertThat(schedule.getCreatedAt()).isEqualTo(now);
        assertThat(schedule.getUpdatedAt()).isEqualTo(now);
    }

    @Test
    @DisplayName("Schedule entity pre-persist sets timestamps (RF-004)")
    void schedule_prePersistSetsTimestamps() {
        Schedule schedule = new Schedule(new Line("Test", "Test"), "Test", DayOfWeek.MONDAY, OperationalCondition.NORMAL);
        // Simulate pre-persist
        schedule.onCreate();
        
        assertThat(schedule.getCreatedAt()).isNotNull();
        assertThat(schedule.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("Schedule entity adds and removes planned trips correctly (RF-006)")
    void schedule_addsAndRemovesPlannedTrips() {
        Schedule schedule = new Schedule(new Line("Test", "Test"), "Test", DayOfWeek.MONDAY, OperationalCondition.NORMAL);
        PlannedTrip trip = new PlannedTrip(schedule, "001", 50, Direction.OUTBOUND);
        
        assertThat(schedule.getPlannedTrips()).isEmpty();
        
        schedule.addPlannedTrip(trip);
        assertThat(schedule.getPlannedTrips()).hasSize(1);
        
        schedule.removePlannedTrip(trip);
        assertThat(schedule.getPlannedTrips()).isEmpty();
    }
}
