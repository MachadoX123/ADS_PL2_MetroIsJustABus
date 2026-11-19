package com.metroisjustabus.core.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for LineStop join entity.
 * 
 * Traceability:
 * - RF-003: LineStop maintains sequence of stops in a line
 * - TASK-NET-09: Verifiable completion condition
 */
class LineStopTest {

    @Test
    @DisplayName("LineStop entity initializes with default values (RF-003)")
    void lineStop_initializesWithDefaultValues() {
        LineStop lineStop = new LineStop();
        
        assertThat(lineStop.getLine()).isNull();
        assertThat(lineStop.getStop()).isNull();
        assertThat(lineStop.getSequenceNumber()).isEqualTo(0);
    }

    @Test
    @DisplayName("LineStop entity constructor sets all fields correctly (RF-003)")
    void lineStop_constructorSetsAllFields() {
        Line line = new Line("Test Line", "Test");
        Stop stop = new Stop("Test Stop", 0.0, 0.0, "Test");
        int sequenceNumber = 5;
        
        LineStop lineStop = new LineStop(line, stop, sequenceNumber);
        
        assertThat(lineStop.getLine()).isEqualTo(line);
        assertThat(lineStop.getStop()).isEqualTo(stop);
        assertThat(lineStop.getSequenceNumber()).isEqualTo(sequenceNumber);
    }

    @Test
    @DisplayName("LineStop entity setters update fields correctly (RF-003)")
    void lineStop_settersUpdateFields() {
        LineStop lineStop = new LineStop();
        Line line = new Line("Test", "Test");
        Stop stop = new Stop("Test", 0.0, 0.0, "Test");
        int sequenceNumber = 10;
        
        lineStop.setLine(line);
        lineStop.setStop(stop);
        lineStop.setSequenceNumber(sequenceNumber);
        
        assertThat(lineStop.getLine()).isEqualTo(line);
        assertThat(lineStop.getStop()).isEqualTo(stop);
        assertThat(lineStop.getSequenceNumber()).isEqualTo(sequenceNumber);
    }

    @Test
    @DisplayName("LineStop entity equals and hashCode work correctly (RF-003)")
    void lineStop_equalsAndHashCodeWork() {
        Line line1 = new Line("Test", "Test");
        line1.setId(UUID.randomUUID());
        Stop stop1 = new Stop("Test", 0.0, 0.0, "Test");
        stop1.setId(UUID.randomUUID());
        
        LineStop lineStop1 = new LineStop(line1, stop1, 1);
        LineStop lineStop2 = new LineStop(line1, stop1, 1);
        LineStop lineStop3 = new LineStop(line1, stop1, 2);
        
        assertThat(lineStop1).isEqualTo(lineStop2);
        assertThat(lineStop1.hashCode()).isEqualTo(lineStop2.hashCode());
        assertThat(lineStop1).isNotEqualTo(lineStop3);
    }

    @Test
    @DisplayName("LineStop entity with different sequence numbers are not equal (RF-003)")
    void lineStop_differentSequenceNumbersNotEqual() {
        Line line = new Line("Test", "Test");
        line.setId(UUID.randomUUID());
        Stop stop = new Stop("Test", 0.0, 0.0, "Test");
        stop.setId(UUID.randomUUID());
        
        LineStop lineStop1 = new LineStop(line, stop, 1);
        LineStop lineStop2 = new LineStop(line, stop, 2);
        
        assertThat(lineStop1).isNotEqualTo(lineStop2);
    }
}
