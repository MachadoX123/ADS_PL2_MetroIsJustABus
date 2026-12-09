package com.metroisjustabus.core.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Domain entity representing a planned trip for a schedule.
 * Part of the hierarchy: Schedule -> Planned Trip -> Daily Occurrence (RF-006).
 * Aligned with design.md Data Model section.
 */
@Entity
@Table(
    name = "planned_trips",
    indexes = {
        @Index(name = "idx_planned_trips_schedule_id", columnList = "schedule_id"),
        @Index(name = "idx_planned_trips_trip_number", columnList = "trip_number")
    },
    uniqueConstraints = {
        @UniqueConstraint(name = "uq_planned_trips_schedule_trip", columnNames = {"schedule_id", "trip_number"})
    }
)
public class PlannedTrip {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "schedule_id", nullable = false)
    private Schedule schedule;

    @Column(name = "trip_number", nullable = false, length = 50)
    private String tripNumber;

    @Column(name = "capacity", nullable = false)
    private int capacity = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "direction", nullable = false, length = 20)
    private Direction direction = Direction.OUTBOUND;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "plannedTrip", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sequenceNumber ASC")
    private List<DailyOccurrence> dailyOccurrences = new ArrayList<>();

    public PlannedTrip() {
    }

    public PlannedTrip(Schedule schedule, String tripNumber, int capacity, Direction direction) {
        this.schedule = schedule;
        this.tripNumber = tripNumber;
        this.capacity = capacity;
        this.direction = direction;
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

    public Schedule getSchedule() {
        return schedule;
    }

    public void setSchedule(Schedule schedule) {
        this.schedule = schedule;
    }

    public String getTripNumber() {
        return tripNumber;
    }

    public void setTripNumber(String tripNumber) {
        this.tripNumber = tripNumber;
    }

    public int getCapacity() {
        return capacity;
    }

    public void setCapacity(int capacity) {
        this.capacity = capacity;
    }

    public Direction getDirection() {
        return direction;
    }

    public void setDirection(Direction direction) {
        this.direction = direction;
    }

    public boolean isActive() {
        return isActive;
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

    public List<DailyOccurrence> getDailyOccurrences() {
        return dailyOccurrences;
    }

    public void setDailyOccurrences(List<DailyOccurrence> dailyOccurrences) {
        this.dailyOccurrences = dailyOccurrences;
    }

    // Helper methods
    public void addDailyOccurrence(DailyOccurrence dailyOccurrence) {
        dailyOccurrence.setPlannedTrip(this);
        this.dailyOccurrences.add(dailyOccurrence);
    }

    public void removeDailyOccurrence(DailyOccurrence dailyOccurrence) {
        dailyOccurrence.setPlannedTrip(null);
        this.dailyOccurrences.remove(dailyOccurrence);
    }
}
