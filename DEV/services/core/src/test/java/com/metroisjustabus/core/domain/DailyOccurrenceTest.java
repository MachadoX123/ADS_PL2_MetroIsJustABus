package com.metroisjustabus.core.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Time;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for TripStopTime domain entity.
 * 
 * Traceability:
 * - RF-004: TripStopTime contains expected times at each stop
 * - TASK-NET-12: Verifiable completion condition
 */
class TripStopTimeTest {

    @Test
    @DisplayName("TripStopTime entity initializes with default values (RF-004)")
    void tripStopTime_initializesWithDefaultValues() {
        TripStopTime tripStopTime = new TripStopTime();
        
        assertThat(tripStopTime.getId()).isNull();
        assertThat(tripStopTime.getPlannedTrip()).isNull();
        assertThat(tripStopTime.getStop()).isNull();
        assertThat(tripStopTime.getExpectedTime()).isNull();
        assertThat(tripStopTime.getSequenceNumber()).isEqualTo(0);
    }

    @Test
    @DisplayName("TripStopTime entity constructor sets all fields correctly (RF-004)")
    void tripStopTime_constructorSetsAllFields() {
        PlannedTrip plannedTrip = new PlannedTrip(
            new Schedule(new Line("Test", "Test"), "Test", DayOfWeek.MONDAY, OperationalCondition.NORMAL),
            "001", 50, Direction.OUTBOUND);
        Stop stop = new Stop("Test Stop", 0.0, 0.0, "Test");
        Time expectedTime = Time.valueOf("09:00:00");
        int sequenceNumber = 5;
        
        TripStopTime tripStopTime = new TripStopTime(plannedTrip, stop, expectedTime, sequenceNumber);
        
        assertThat(tripStopTime.getPlannedTrip()).isEqualTo(plannedTrip);
        assertThat(tripStopTime.getStop()).isEqualTo(stop);
        assertThat(tripStopTime.getExpectedTime()).isEqualTo(expectedTime);
        assertThat(tripStopTime.getSequenceNumber()).isEqualTo(sequenceNumber);
        assertThat(tripStopTime.getCreatedAt()).isNotNull();
        assertThat(tripStopTime.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("TripStopTime entity setters update fields correctly (RF-004)")
    void tripStopTime_settersUpdateFields() {
        TripStopTime tripStopTime = new TripStopTime();
        PlannedTrip plannedTrip = new PlannedTrip(
            new Schedule(new Line("Test", "Test"), "Test", DayOfWeek.MONDAY, OperationalCondition.NORMAL),
            "001", 50, Direction.OUTBOUND);
        Stop stop = new Stop("Test", 0.0, 0.0, "Test");
        Time expectedTime = Time.valueOf("10:00:00");
        int sequenceNumber = 10;
        Instant now = Instant.now();
        
        tripStopTime.setPlannedTrip(plannedTrip);
        tripStopTime.setStop(stop);
        tripStopTime.setExpectedTime(expectedTime);
        tripStopTime.setSequenceNumber(sequenceNumber);
        tripStopTime.setCreatedAt(now);
        tripStopTime.setUpdatedAt(now);
        
        assertThat(tripStopTime.getPlannedTrip()).isEqualTo(plannedTrip);
        assertThat(tripStopTime.getStop()).isEqualTo(stop);
        assertThat(tripStopTime.getExpectedTime()).isEqualTo(expectedTime);
        assertThat(tripStopTime.getSequenceNumber()).isEqualTo(sequenceNumber);
        assertThat(tripStopTime.getCreatedAt()).isEqualTo(now);
        assertThat(tripStopTime.getUpdatedAt()).isEqualTo(now);
    }

    @Test
    @DisplayName("TripStopTime entity pre-persist sets timestamps (RF-004)")
    void tripStopTime_prePersistSetsTimestamps() {
        TripStopTime tripStopTime = new TripStopTime(
            new PlannedTrip(
                new Schedule(new Line("Test", "Test"), "Test", DayOfWeek.MONDAY, OperationalCondition.NORMAL),
                "001", 50, Direction.OUTBOUND),
            new Stop("Test", 0.0, 0.0, "Test"),
            Time.valueOf("08:00:00"), 1);
        // Simulate pre-persist
        tripStopTime.onCreate();
        
        assertThat(tripStopTime.getCreatedAt()).isNotNull();
        assertThat(tripStopTime.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("TripStopTime entity maintains sequence order (RF-003)")
    void tripStopTime_maintainsSequenceOrder() {
        PlannedTrip plannedTrip = new PlannedTrip(
            new Schedule(new Line("Test", "Test"), "Test", DayOfWeek.MONDAY, OperationalCondition.NORMAL),
            "001", 50, Direction.OUTBOUND);
        Stop stop1 = new Stop("Stop 1", 0.0, 0.0, "Test");
        Stop stop2 = new Stop("Stop 2", 1.0, 1.0, "Test");
        
        TripStopTime stopTime1 = new TripStopTime(plannedTrip, stop1, Time.valueOf("08:00:00"), 1);
        TripStopTime stopTime2 = new TripStopTime(plannedTrip, stop2, Time.valueOf("09:00:00"), 2);
        
        assertThat(stopTime1.getSequenceNumber()).isEqualTo(1);
        assertThat(stopTime2.getSequenceNumber()).isEqualTo(2);
        assertThat(stopTime1.getSequenceNumber()).isLessThan(stopTime2.getSequenceNumber());
    }
}
