package com.metroisjustabus.core.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Domain entity representing a schedule template for a bus line.
 * Schedules can vary by day of week and operational conditions (RF-005).
 * Part of the hierarchy: Schedule -> Planned Trip -> Daily Occurrence (RF-006).
 * Aligned with design.md Data Model section.
 */
@Entity
@Table(
    name = "schedules",
    indexes = {
        @Index(name = "idx_schedules_line_id", columnList = "line_id"),
        @Index(name = "idx_schedules_day_condition", columnList = "day_of_week,operational_condition"),
        @Index(name = "idx_schedules_is_active", columnList = "is_active")
    }
)
public class Schedule {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "line_id", nullable = false)
    private Line line;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "day_of_week", nullable = false, length = 20)
    private DayOfWeek dayOfWeek;

    @Enumerated(EnumType.STRING)
    @Column(name = "operational_condition", nullable = false, length = 20)
    private OperationalCondition operationalCondition = OperationalCondition.NORMAL;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "schedule", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("tripNumber ASC")
    private List<PlannedTrip> plannedTrips = new ArrayList<>();

    public Schedule() {
    }

    public Schedule(Line line, String name, DayOfWeek dayOfWeek, OperationalCondition operationalCondition) {
        this.line = line;
        this.name = name;
        this.dayOfWeek = dayOfWeek;
        this.operationalCondition = operationalCondition;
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

    public Line getLine() {
        return line;
    }

    public void setLine(Line line) {
        this.line = line;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public DayOfWeek getDayOfWeek() {
        return dayOfWeek;
    }

    public void setDayOfWeek(DayOfWeek dayOfWeek) {
        this.dayOfWeek = dayOfWeek;
    }

    public OperationalCondition getOperationalCondition() {
        return operationalCondition;
    }

    public void setOperationalCondition(OperationalCondition operationalCondition) {
        this.operationalCondition = operationalCondition;
    }

    public boolean isActive() {
        return isActive;
    }

    public void setActive(boolean active) {
        isActive = active;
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

    public List<PlannedTrip> getPlannedTrips() {
        return plannedTrips;
    }

    public void setPlannedTrips(List<PlannedTrip> plannedTrips) {
        this.plannedTrips = plannedTrips;
    }

    // Helper methods
    public void addPlannedTrip(PlannedTrip plannedTrip) {
        plannedTrip.setSchedule(this);
        this.plannedTrips.add(plannedTrip);
    }

    public void removePlannedTrip(PlannedTrip plannedTrip) {
        plannedTrip.setSchedule(null);
        this.plannedTrips.remove(plannedTrip);
    }
}
