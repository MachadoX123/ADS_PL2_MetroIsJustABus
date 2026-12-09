package com.metroisjustabus.ticketing.validation;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** An accepted validation. Its ID is also used to identify the occupancy event. */
@Entity
@Table(name = "ticket_validations")
public class TicketValidation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "ticket_id", nullable = false, updatable = false)
    private UUID ticketId;

    @Column(name = "occurrence_id", nullable = false, updatable = false)
    private UUID occurrenceId;

    @Column(name = "planned_trip_id", nullable = false, updatable = false)
    private UUID plannedTripId;

    @Column(name = "service_date", nullable = false, updatable = false)
    private LocalDate serviceDate;

    @Column(name = "operator_id", nullable = false, updatable = false)
    private UUID operatorId;

    @Column(name = "idempotency_key", nullable = false, updatable = false, length = 255)
    private String idempotencyKey;

    @Column(name = "validated_at", nullable = false, updatable = false)
    private Instant validatedAt;

    @Column(name = "outcome", nullable = false, updatable = false, length = 16)
    private String outcome = "ACCEPTED";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false, updatable = false)
    private Instant updatedAt;

    protected TicketValidation() {
        // Required by JPA.
    }

    public TicketValidation(UUID ticketId, UUID occurrenceId, UUID plannedTripId, LocalDate serviceDate,
                            UUID operatorId, String idempotencyKey, Instant validatedAt) {
        this.ticketId = ticketId;
        this.occurrenceId = occurrenceId;
        this.plannedTripId = plannedTripId;
        this.serviceDate = serviceDate;
        this.operatorId = operatorId;
        this.idempotencyKey = idempotencyKey;
        this.validatedAt = validatedAt;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getTicketId() { return ticketId; }
    public UUID getOccurrenceId() { return occurrenceId; }
    public UUID getPlannedTripId() { return plannedTripId; }
    public LocalDate getServiceDate() { return serviceDate; }
    public UUID getOperatorId() { return operatorId; }
    public Instant getValidatedAt() { return validatedAt; }
    public String getOutcome() { return outcome; }
}
