package com.metroisjustabus.core.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Domain entity representing a disruption in the MetroIsJustABus network.
 * Disruptions are registered manually by staff (RF-007, RF-010) and can
 * affect a complete line, individual stops, particular trips, or periods
 * of operation (RF-008). Active disruptions are reflected in passenger-facing
 * information (RF-011, RF-013).
 */
@Entity
@Table(
    name = "disruptions",
    indexes = {
        @Index(name = "idx_disruptions_status", columnList = "status"),
        @Index(name = "idx_disruptions_line_id", columnList = "line_id"),
        @Index(name = "idx_disruptions_planned_trip_id", columnList = "planned_trip_id"),
        @Index(name = "idx_disruptions_created_by", columnList = "created_by")
    }
)
public class Disruption {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private DisruptionType type;

    @Column(name = "message", nullable = false, columnDefinition = "TEXT")
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope_type", nullable = false, length = 20)
    private DisruptionScope scopeType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "line_id")
    private Line line;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "stop_ids", columnDefinition = "JSONB")
    private List<UUID> stopIds;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "planned_trip_id")
    private PlannedTrip plannedTrip;

    @Column(name = "start_time")
    private Instant startTime;

    @Column(name = "end_time")
    private Instant endTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private DisruptionStatus status = DisruptionStatus.ACTIVE;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Disruption() {
    }

    public Disruption(DisruptionType type, String message, DisruptionScope scopeType,
                      Line line, List<UUID> stopIds, PlannedTrip plannedTrip,
                      Instant startTime, Instant endTime, User createdBy) {
        this.type = type;
        this.message = message;
        this.scopeType = scopeType;
        this.line = line;
        this.stopIds = stopIds;
        this.plannedTrip = plannedTrip;
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = DisruptionStatus.ACTIVE;
        this.createdBy = createdBy;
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
        if (this.status == null) {
            this.status = DisruptionStatus.ACTIVE;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    /**
     * Checks whether this disruption is currently active at the given reference time,
     * considering the optional period bounds (RF-008).
     */
    public boolean isActiveAt(Instant referenceTime) {
        if (this.status != DisruptionStatus.ACTIVE) {
            return false;
        }
        if (this.startTime != null && referenceTime.isBefore(this.startTime)) {
            return false;
        }
        if (this.endTime != null && referenceTime.isAfter(this.endTime)) {
            return false;
        }
        return true;
    }

    // Getters and Setters

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public DisruptionType getType() { return type; }
    public void setType(DisruptionType type) { this.type = type; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public DisruptionScope getScopeType() { return scopeType; }
    public void setScopeType(DisruptionScope scopeType) { this.scopeType = scopeType; }

    public Line getLine() { return line; }
    public void setLine(Line line) { this.line = line; }

    public List<UUID> getStopIds() { return stopIds; }
    public void setStopIds(List<UUID> stopIds) { this.stopIds = stopIds; }

    public PlannedTrip getPlannedTrip() { return plannedTrip; }
    public void setPlannedTrip(PlannedTrip plannedTrip) { this.plannedTrip = plannedTrip; }

    public Instant getStartTime() { return startTime; }
    public void setStartTime(Instant startTime) { this.startTime = startTime; }

    public Instant getEndTime() { return endTime; }
    public void setEndTime(Instant endTime) { this.endTime = endTime; }

    public DisruptionStatus getStatus() { return status; }
    public void setStatus(DisruptionStatus status) { this.status = status; }

    public Instant getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(Instant resolvedAt) { this.resolvedAt = resolvedAt; }

    public User getCreatedBy() { return createdBy; }
    public void setCreatedBy(User createdBy) { this.createdBy = createdBy; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
