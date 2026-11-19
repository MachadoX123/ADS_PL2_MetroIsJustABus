package com.metroisjustabus.core.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Time;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for DailyOccurrence domain entity.
 *
 * Traceability:
 * - RF-004: DailyOccurrence contains expected times at each stop
 * - RF-006: Schedule -> Planned Trip -> Daily Occurrence hierarchy
 * - TASK-NET-12: Verifiable completion condition
 */
class DailyOccurrenceTest {

    @Test
    @DisplayName("DailyOccurrence entity initializes with default values (RF-004)")
    void dailyOccurrence_initializesWithDefaultValues() {
        DailyOccurrence dailyOccurrence = new DailyOccurrence();

        assertThat(dailyOccurrence.getId()).isNull();
        assertThat(dailyOccurrence.getPlannedTrip()).isNull();
        assertThat(dailyOccurrence.getStop()).isNull();
        assertThat(dailyOccurrence.getExpectedTime()).isNull();
        assertThat(dailyOccurrence.getSequenceNumber()).isEqualTo(0);
    }

    @Test
    @DisplayName("DailyOccurrence entity constructor sets all fields correctly (RF-004)")
    void dailyOccurrence_constructorSetsAllFields() {
        PlannedTrip plannedTrip = new PlannedTrip(
            new Schedule(new Line("Test", "Test"), "Test", DayOfWeek.MONDAY, OperationalCondition.NORMAL),
            "001", 50, Direction.OUTBOUND);
        Stop stop = new Stop("Test Stop", 0.0, 0.0, "Test");
        Time expectedTime = Time.valueOf("09:00:00");
        int sequenceNumber = 5;

        DailyOccurrence dailyOccurrence = new DailyOccurrence(plannedTrip, stop, expectedTime, sequenceNumber);

        assertThat(dailyOccurrence.getPlannedTrip()).isEqualTo(plannedTrip);
        assertThat(dailyOccurrence.getStop()).isEqualTo(stop);
        assertThat(dailyOccurrence.getExpectedTime()).isEqualTo(expectedTime);
        assertThat(dailyOccurrence.getSequenceNumber()).isEqualTo(sequenceNumber);
        assertThat(dailyOccurrence.getCreatedAt()).isNotNull();
        assertThat(dailyOccurrence.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("DailyOccurrence entity setters update fields correctly (RF-004)")
    void dailyOccurrence_settersUpdateFields() {
        DailyOccurrence dailyOccurrence = new DailyOccurrence();
        PlannedTrip plannedTrip = new PlannedTrip(
            new Schedule(new Line("Test", "Test"), "Test", DayOfWeek.MONDAY, OperationalCondition.NORMAL),
            "001", 50, Direction.OUTBOUND);
        Stop stop = new Stop("Test", 0.0, 0.0, "Test");
        Time expectedTime = Time.valueOf("10:00:00");
        int sequenceNumber = 10;
        Instant now = Instant.now();

        dailyOccurrence.setPlannedTrip(plannedTrip);
        dailyOccurrence.setStop(stop);
        dailyOccurrence.setExpectedTime(expectedTime);
        dailyOccurrence.setSequenceNumber(sequenceNumber);
        dailyOccurrence.setCreatedAt(now);
        dailyOccurrence.setUpdatedAt(now);

        assertThat(dailyOccurrence.getPlannedTrip()).isEqualTo(plannedTrip);
        assertThat(dailyOccurrence.getStop()).isEqualTo(stop);
        assertThat(dailyOccurrence.getExpectedTime()).isEqualTo(expectedTime);
        assertThat(dailyOccurrence.getSequenceNumber()).isEqualTo(sequenceNumber);
        assertThat(dailyOccurrence.getCreatedAt()).isEqualTo(now);
        assertThat(dailyOccurrence.getUpdatedAt()).isEqualTo(now);
    }

    @Test
    @DisplayName("DailyOccurrence entity pre-persist sets timestamps (RF-004)")
    void dailyOccurrence_prePersistSetsTimestamps() {
        DailyOccurrence dailyOccurrence = new DailyOccurrence(
            new PlannedTrip(
                new Schedule(new Line("Test", "Test"), "Test", DayOfWeek.MONDAY, OperationalCondition.NORMAL),
                "001", 50, Direction.OUTBOUND),
            new Stop("Test", 0.0, 0.0, "Test"),
            Time.valueOf("08:00:00"), 1);
        // Simulate pre-persist
        dailyOccurrence.onCreate();

        assertThat(dailyOccurrence.getCreatedAt()).isNotNull();
        assertThat(dailyOccurrence.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("DailyOccurrence entity maintains sequence order (RF-003)")
    void dailyOccurrence_maintainsSequenceOrder() {
        PlannedTrip plannedTrip = new PlannedTrip(
            new Schedule(new Line("Test", "Test"), "Test", DayOfWeek.MONDAY, OperationalCondition.NORMAL),
            "001", 50, Direction.OUTBOUND);
        Stop stop1 = new Stop("Stop 1", 0.0, 0.0, "Test");
        Stop stop2 = new Stop("Stop 2", 1.0, 1.0, "Test");

        DailyOccurrence occurrence1 = new DailyOccurrence(plannedTrip, stop1, Time.valueOf("08:00:00"), 1);
        DailyOccurrence occurrence2 = new DailyOccurrence(plannedTrip, stop2, Time.valueOf("09:00:00"), 2);

        assertThat(occurrence1.getSequenceNumber()).isEqualTo(1);
        assertThat(occurrence2.getSequenceNumber()).isEqualTo(2);
        assertThat(occurrence1.getSequenceNumber()).isLessThan(occurrence2.getSequenceNumber());
    }
}
