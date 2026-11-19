package com.metroisjustabus.core.domain;

import jakarta.persistence.*;
import java.sql.Time;
import java.time.Instant;
import java.util.UUID;

/**
 * Domain entity representing a daily occurrence of a planned trip at a stop.
 * Contains the expected time at which a trip serves each stop (RF-004).
 * Part of the hierarchy: Schedule -> Planned Trip -> Daily Occurrence (RF-006).
 * Aligned with design.md Data Model section.
 */
@Entity
@Table(
    name = "daily_occurrences",
    indexes = {
        @Index(name = "idx_daily_occurrences_planned_trip_id", columnList = "planned_trip_id"),
        @Index(name = "idx_daily_occurrences_stop_id", columnList = "stop_id"),
        @Index(name = "idx_daily_occurrences_sequence", columnList = "sequence_number")
    },
    uniqueConstraints = {
        @UniqueConstraint(name = "uq_daily_occurrences_trip_stop", columnNames = {"planned_trip_id", "stop_id"}),
        @UniqueConstraint(name = "uq_daily_occurrences_trip_sequence", columnNames = {"planned_trip_id", "sequence_number"})
    }
)
public class DailyOccurrence {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "planned_trip_id", nullable = false)
    private PlannedTrip plannedTrip;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "stop_id", nullable = false)
    private Stop stop;

    @Column(name = "expected_time", nullable = false)
    private Time expectedTime;

    @Column(name = "sequence_number", nullable = false)
    private int sequenceNumber;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public DailyOccurrence() {
    }

    public DailyOccurrence(PlannedTrip plannedTrip, Stop stop, Time expectedTime, int sequenceNumber) {
        this.plannedTrip = plannedTrip;
        this.stop = stop;
        this.expectedTime = expectedTime;
        this.sequenceNumber = sequenceNumber;
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
        if (this.updatedAt == null) {
            this.updatedAt = Instant.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    // Getters and Setters

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public PlannedTrip getPlannedTrip() {
        return plannedTrip;
    }

    public void setPlannedTrip(PlannedTrip plannedTrip) {
        this.plannedTrip = plannedTrip;
    }

    public Stop getStop() {
        return stop;
    }

    public void setStop(Stop stop) {
        this.stop = stop;
    }

    public Time getExpectedTime() {
        return expectedTime;
    }

    public void setExpectedTime(Time expectedTime) {
        this.expectedTime = expectedTime;
    }

    public int getSequenceNumber() {
        return sequenceNumber;
    }

    public void setSequenceNumber(int sequenceNumber) {
        this.sequenceNumber = sequenceNumber;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
