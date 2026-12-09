package com.metroisjustabus.core.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Immutable revision snapshot of a disruption at each lifecycle transition (RF-055).
 * Rows are append-only and never overwritten or deleted by later updates.
 */
@Entity
@Table(
    name = "disruption_history",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uq_disruption_history_disruption_version",
            columnNames = {"disruption_id", "version"}
        )
    },
    indexes = {
        @Index(name = "idx_disruption_history_disruption_version", columnList = "disruption_id, version"),
        @Index(name = "idx_disruption_history_changed_at", columnList = "changed_at")
    }
)
public class DisruptionHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "disruption_id", nullable = false, updatable = false)
    private UUID disruptionId;

    @Column(name = "version", nullable = false, updatable = false)
    private int version;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, updatable = false, length = 20)
    private DisruptionHistoryEventType eventType;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, updatable = false, length = 20)
    private DisruptionType type;

    @Column(name = "message", nullable = false, updatable = false, columnDefinition = "TEXT")
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope_type", nullable = false, updatable = false, length = 20)
    private DisruptionScope scopeType;

    @Column(name = "line_id", updatable = false)
    private UUID lineId;

    @Column(name = "line_name", updatable = false, length = 255)
    private String lineName;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "stop_ids", updatable = false, columnDefinition = "JSONB")
    private List<UUID> stopIds;

    @Column(name = "planned_trip_id", updatable = false)
    private UUID plannedTripId;

    @Column(name = "planned_trip_label", updatable = false, length = 255)
    private String plannedTripLabel;

    @Column(name = "start_time", updatable = false)
    private Instant startTime;

    @Column(name = "end_time", updatable = false)
    private Instant endTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, updatable = false, length = 20)
    private DisruptionStatus status;

    @Column(name = "resolved_at", updatable = false)
    private Instant resolvedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "changed_by", updatable = false)
    private User changedBy;

    @Column(name = "changed_at", nullable = false, updatable = false)
    private Instant changedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false, updatable = false)
    private Instant updatedAt;

    protected DisruptionHistory() {
        // Required by JPA.
    }

    public static DisruptionHistory snapshot(
            Disruption disruption,
            int version,
            DisruptionHistoryEventType eventType,
            User actor,
            Instant changedAt) {
        DisruptionHistory entry = new DisruptionHistory();
        entry.disruptionId = disruption.getId();
        entry.version = version;
        entry.eventType = eventType;
        entry.type = disruption.getType();
        entry.message = disruption.getMessage();
        entry.scopeType = disruption.getScopeType();
        if (disruption.getLine() != null) {
            entry.lineId = disruption.getLine().getId();
            entry.lineName = disruption.getLine().getName();
        }
        entry.stopIds = disruption.getStopIds() != null ? List.copyOf(disruption.getStopIds()) : null;
        if (disruption.getPlannedTrip() != null) {
            PlannedTrip trip = disruption.getPlannedTrip();
            entry.plannedTripId = trip.getId();
            Schedule schedule = trip.getSchedule();
            entry.plannedTripLabel = (schedule != null ? schedule.getName() + " — " : "")
                    + "Trip " + trip.getTripNumber() + " (" + trip.getDirection() + ")";
        }
        entry.startTime = disruption.getStartTime();
        entry.endTime = disruption.getEndTime();
        entry.status = disruption.getStatus();
        entry.resolvedAt = disruption.getResolvedAt();
        entry.changedBy = actor != null ? actor : disruption.getCreatedBy();
        entry.changedAt = changedAt != null ? changedAt : Instant.now();
        entry.createdAt = entry.changedAt;
        entry.updatedAt = entry.changedAt;
        return entry;
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (this.changedAt == null) {
            this.changedAt = now;
        }
        if (this.createdAt == null) {
            this.createdAt = this.changedAt;
        }
        if (this.updatedAt == null) {
            this.updatedAt = this.changedAt;
        }
    }

    public UUID getId() { return id; }
    public UUID getDisruptionId() { return disruptionId; }
    public int getVersion() { return version; }
    public DisruptionHistoryEventType getEventType() { return eventType; }
    public DisruptionType getType() { return type; }
    public String getMessage() { return message; }
    public DisruptionScope getScopeType() { return scopeType; }
    public UUID getLineId() { return lineId; }
    public String getLineName() { return lineName; }
    public List<UUID> getStopIds() { return stopIds; }
    public UUID getPlannedTripId() { return plannedTripId; }
    public String getPlannedTripLabel() { return plannedTripLabel; }
    public Instant getStartTime() { return startTime; }
    public Instant getEndTime() { return endTime; }
    public DisruptionStatus getStatus() { return status; }
    public Instant getResolvedAt() { return resolvedAt; }
    public User getChangedBy() { return changedBy; }
    public Instant getChangedAt() { return changedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
