package com.metroisjustabus.core.domain;

import java.io.Serializable;
import java.util.UUID;

/**
 * Composite primary key for LineStop entity.
 * Aligned with design.md Data Model section.
 */
public class LineStopId implements Serializable {

    private UUID line;
    private UUID stop;

    public LineStopId() {
    }

    public LineStopId(UUID line, UUID stop) {
        this.line = line;
        this.stop = stop;
    }

    // Getters and Setters

    public UUID getLine() {
        return line;
    }

    public void setLine(UUID line) {
        this.line = line;
    }

    public UUID getStop() {
        return stop;
    }

    public void setStop(UUID stop) {
        this.stop = stop;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        LineStopId that = (LineStopId) o;
        return line != null && line.equals(that.line) &&
               stop != null && stop.equals(that.stop);
    }

    @Override
    public int hashCode() {
        return (line != null ? line.hashCode() : 0) + 
               (stop != null ? stop.hashCode() : 0);
    }
}
