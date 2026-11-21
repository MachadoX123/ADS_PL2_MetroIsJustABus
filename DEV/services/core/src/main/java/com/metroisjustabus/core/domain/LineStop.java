package com.metroisjustabus.core.domain;

import jakarta.persistence.*;
import java.util.UUID;

/**
 * Join entity representing the relationship between a Line and a Stop.
 * Maintains the ordered sequence of stops for each line (RF-003).
 * Aligned with design.md Data Model section.
 */
@Entity
@Table(
    name = "line_stops",
    indexes = {
        @Index(name = "idx_line_stops_line_id", columnList = "line_id"),
        @Index(name = "idx_line_stops_stop_id", columnList = "stop_id"),
        @Index(name = "idx_line_stops_sequence", columnList = "sequence_number")
    }
)
@IdClass(LineStopId.class)
public class LineStop {

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "line_id", nullable = false)
    private Line line;

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "stop_id", nullable = false)
    private Stop stop;

    @Column(name = "sequence_number", nullable = false)
    private int sequenceNumber;

    public LineStop() {
    }

    public LineStop(Line line, Stop stop, int sequenceNumber) {
        this.line = line;
        this.stop = stop;
        this.sequenceNumber = sequenceNumber;
    }

    // Getters and Setters

    public Line getLine() {
        return line;
    }

    public void setLine(Line line) {
        this.line = line;
    }

    public Stop getStop() {
        return stop;
    }

    public void setStop(Stop stop) {
        this.stop = stop;
    }

    public int getSequenceNumber() {
        return sequenceNumber;
    }

    public void setSequenceNumber(int sequenceNumber) {
        this.sequenceNumber = sequenceNumber;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        LineStop lineStop = (LineStop) o;
        return sequenceNumber == lineStop.sequenceNumber &&
               line != null && line.equals(lineStop.line) &&
               stop != null && stop.equals(lineStop.stop);
    }

    @Override
    public int hashCode() {
        int result = line != null ? line.hashCode() : 0;
        result = 31 * result + (stop != null ? stop.hashCode() : 0);
        result = 31 * result + sequenceNumber;
        return result;
    }
}
