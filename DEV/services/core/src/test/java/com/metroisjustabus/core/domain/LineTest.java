package com.metroisjustabus.core.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for Line domain entity.
 * 
 * Traceability:
 * - RF-001: Line entity supports network consultation
 * - RF-003: Line maintains ordered sequence of stops
 * - TASK-NET-07: Verifiable completion condition
 */
class LineTest {

    @Test
    @DisplayName("Line entity initializes with default values (RF-001)")
    void line_initializesWithDefaultValues() {
        Line line = new Line();
        
        assertThat(line.getId()).isNull();
        assertThat(line.getName()).isNull();
        assertThat(line.getDescription()).isNull();
        assertThat(line.isActive()).isTrue();
        assertThat(line.getStops()).isNotNull().isEmpty();
        assertThat(line.getSchedules()).isNotNull().isEmpty();
    }

    @Test
    @DisplayName("Line entity constructor sets all fields correctly (RF-001)")
    void line_constructorSetsAllFields() {
        String name = "Downtown Line";
        String description = "Serves downtown area";
        
        Line line = new Line(name, description);
        
        assertThat(line.getName()).isEqualTo(name);
        assertThat(line.getDescription()).isEqualTo(description);
        assertThat(line.isActive()).isTrue();
        assertThat(line.getCreatedAt()).isNotNull();
        assertThat(line.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("Line entity maintains stop order via sequence (RF-003)")
    void line_maintainsStopOrder() {
        Line line = new Line("Test Line", "Test");
        
        Stop stop1 = new Stop("Stop A", 0.0, 0.0, "First");
        Stop stop2 = new Stop("Stop B", 1.0, 1.0, "Second");
        Stop stop3 = new Stop("Stop C", 2.0, 2.0, "Third");
        
        line.addStop(new LineStop(line, stop1, 1));
        line.addStop(new LineStop(line, stop2, 3));
        line.addStop(new LineStop(line, stop3, 2));
        
        assertThat(line.getStops()).hasSize(3);
        // Verify stops can be sorted by sequence number
        assertThat(line.getStops()
            .stream()
            .sorted((a, b) -> Integer.compare(a.getSequenceNumber(), b.getSequenceNumber()))
            .map(LineStop::getStop)
            .map(Stop::getName)
            .toList())
            .containsExactly("Stop A", "Stop C", "Stop B");
    }

    @Test
    @DisplayName("Line entity setters update fields correctly (RF-001)")
    void line_settersUpdateFields() {
        Line line = new Line();
        UUID id = UUID.randomUUID();
        String name = "Updated Line";
        String description = "Updated Description";
        boolean isActive = false;
        Instant now = Instant.now();
        
        line.setId(id);
        line.setName(name);
        line.setDescription(description);
        line.setActive(isActive);
        line.setCreatedAt(now);
        line.setUpdatedAt(now);
        
        assertThat(line.getId()).isEqualTo(id);
        assertThat(line.getName()).isEqualTo(name);
        assertThat(line.getDescription()).isEqualTo(description);
        assertThat(line.isActive()).isEqualTo(isActive);
        assertThat(line.getCreatedAt()).isEqualTo(now);
        assertThat(line.getUpdatedAt()).isEqualTo(now);
    }

    @Test
    @DisplayName("Line entity pre-persist sets timestamps (RF-001)")
    void line_prePersistSetsTimestamps() {
        Line line = new Line("Test", "Test");
        // Simulate pre-persist
        line.onCreate();
        
        assertThat(line.getCreatedAt()).isNotNull();
        assertThat(line.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("Line entity pre-update updates timestamp (RF-001)")
    void line_preUpdateUpdatesTimestamp() {
        Line line = new Line("Test", "Test");
        Instant original = Instant.now();
        line.setCreatedAt(original);
        line.setUpdatedAt(original);
        
        // Simulate delay
        try { Thread.sleep(10); } catch (InterruptedException e) {}
        
        // Simulate pre-update
        line.onUpdate();
        
        assertThat(line.getCreatedAt()).isEqualTo(original);
        assertThat(line.getUpdatedAt()).isAfter(original);
    }

    @Test
    @DisplayName("Line entity adds and removes stops correctly (RF-003)")
    void line_addsAndRemovesStops() {
        Line line = new Line("Test", "Test");
        Stop stop = new Stop("Stop", 0.0, 0.0, "Test");
        LineStop lineStop = new LineStop(line, stop, 1);
        
        assertThat(line.getStops()).isEmpty();
        
        line.addStop(lineStop);
        assertThat(line.getStops()).hasSize(1);
        
        line.removeStop(lineStop);
        assertThat(line.getStops()).isEmpty();
    }

    @Test
    @DisplayName("Line entity adds and removes schedules correctly (RF-006)")
    void line_addsAndRemovesSchedules() {
        Line line = new Line("Test", "Test");
        Schedule schedule = new Schedule(line, "Morning", DayOfWeek.MONDAY, OperationalCondition.NORMAL);
        
        assertThat(line.getSchedules()).isEmpty();
        
        line.addSchedule(schedule);
        assertThat(line.getSchedules()).hasSize(1);
        
        line.removeSchedule(schedule);
        assertThat(line.getSchedules()).isEmpty();
    }
}
