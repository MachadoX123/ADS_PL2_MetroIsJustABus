package com.metroisjustabus.ticketing.ticket;

import com.metroisjustabus.ticketing.catalogue.TicketType;
import com.metroisjustabus.ticketing.purchase.Purchase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/** An issued ticket and its state at the point of use. */
@Entity
@Table(name = "tickets")
public class Ticket {

    // Provisional RF-026 policy, pending team confirmation (RV-02).
    private static final Duration JOURNEY_VALIDITY = Duration.ofDays(365);

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "purchase_id", nullable = false, unique = true)
    private Purchase purchase;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_type_id", nullable = false)
    private TicketType ticketType;

    // External Core identity, not an FK to core_db.
    @Column(name = "passenger_id", nullable = false)
    private UUID passengerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "state", nullable = false, length = 32)
    private TicketState state = TicketState.COMPRADO;

    @Column(name = "remaining_journeys")
    private Integer remainingJourneys;

    @Column(name = "first_validated_at")
    private Instant firstValidatedAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Ticket() {
        // Required by JPA.
    }

    /** Does not activate a time-based pass or consume a journey on issuance. */
    public Ticket(Purchase purchase, TicketType ticketType, UUID passengerId,
                  Integer remainingJourneys) {
        this.purchase = purchase;
        this.ticketType = ticketType;
        this.passengerId = passengerId;
        this.remainingJourneys = remainingJourneys;
    }

    void consumeJourney(Instant validatedAt) {
        if (firstValidatedAt == null) {
            firstValidatedAt = validatedAt;
        }
        remainingJourneys--;
        state = remainingJourneys == 0 ? TicketState.ESGOTADO : TicketState.ATIVO;
    }

    void activatePass(Instant validatedAt, Instant expiry) {
        firstValidatedAt = validatedAt;
        expiresAt = expiry;
        state = TicketState.ATIVO;
    }

    /** Stored deadlines take precedence; journey tickets without one expire from issuance. */
    public Instant effectiveExpiry() {
        if (expiresAt != null || remainingJourneys == null) {
            return expiresAt;
        }
        return createdAt.plus(JOURNEY_VALIDITY);
    }

    /** Read projection only: terminal states retain priority and no state is persisted. */
    public TicketState effectiveState(Instant at) {
        if (state == TicketState.COMPRADO || state == TicketState.ATIVO) {
            Instant expiry = effectiveExpiry();
            if (expiry != null && !at.isBefore(expiry)) {
                return TicketState.EXPIRADO;
            }
        }
        return state;
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        updatedAt = Instant.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public Purchase getPurchase() { return purchase; }
    public TicketType getTicketType() { return ticketType; }
    public UUID getPassengerId() { return passengerId; }
    public TicketState getState() { return state; }
    public Integer getRemainingJourneys() { return remainingJourneys; }
    public Instant getFirstValidatedAt() { return firstValidatedAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
