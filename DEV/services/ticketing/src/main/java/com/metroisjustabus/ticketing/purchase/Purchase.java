package com.metroisjustabus.ticketing.purchase;

import com.metroisjustabus.ticketing.catalogue.TicketType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Persistent purchase operation. Its status is distinct from a ticket's validation state. */
@Entity
@Table(name = "purchases", uniqueConstraints = {
        @UniqueConstraint(name = "uq_purchases_passenger_key", columnNames = {"passenger_id", "idempotency_key"}),
        @UniqueConstraint(name = "uq_purchases_payment_operation", columnNames = "payment_operation_id")
})
public class Purchase {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    // The Core identity is an external UUID, not a cross-database JPA relation.
    @Column(name = "passenger_id", nullable = false)
    private UUID passengerId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_type_id", nullable = false)
    private TicketType ticketType;

    @Column(name = "idempotency_key", nullable = false, length = 255)
    private String idempotencyKey;

    @Column(name = "request_fingerprint", nullable = false, length = 64)
    private String requestFingerprint;

    // Provisional purchase/Saga status; intentionally distinct from ticket state.
    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "amount_snapshot", nullable = false, precision = 10, scale = 2)
    private BigDecimal amountSnapshot;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "currency_snapshot", nullable = false, length = 3, columnDefinition = "char(3)")
    private String currencySnapshot;

    @Column(name = "payment_operation_id", nullable = false, unique = true)
    private UUID paymentOperationId;

    @Column(name = "payment_reference", length = 255)
    private String paymentReference;

    @Column(name = "last_error_code", length = 80)
    private String lastErrorCode;

    // Recovery coordination is durable; a lease prevents simultaneous workers.
    @Column(name = "recovery_attempts", nullable = false)
    private int recoveryAttempts;

    @Column(name = "recovery_lease_token")
    private UUID recoveryLeaseToken;

    @Column(name = "recovery_lease_until")
    private Instant recoveryLeaseUntil;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Purchase() {
        // Required by JPA.
    }

    public Purchase(UUID passengerId, TicketType ticketType, String idempotencyKey,
                    String requestFingerprint, String status, BigDecimal amountSnapshot,
                    String currencySnapshot, UUID paymentOperationId) {
        this.passengerId = passengerId;
        this.ticketType = ticketType;
        this.idempotencyKey = idempotencyKey;
        this.requestFingerprint = requestFingerprint;
        this.status = status;
        this.amountSnapshot = amountSnapshot;
        this.currencySnapshot = currencySnapshot;
        this.paymentOperationId = paymentOperationId;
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
    public UUID getPassengerId() { return passengerId; }
    public TicketType getTicketType() { return ticketType; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public String getRequestFingerprint() { return requestFingerprint; }
    public String getStatus() { return status; }
    public BigDecimal getAmountSnapshot() { return amountSnapshot; }
    public String getCurrencySnapshot() { return currencySnapshot; }
    public UUID getPaymentOperationId() { return paymentOperationId; }
    public String getPaymentReference() { return paymentReference; }
    public String getLastErrorCode() { return lastErrorCode; }
    public int getRecoveryAttempts() { return recoveryAttempts; }
    public UUID getRecoveryLeaseToken() { return recoveryLeaseToken; }
    public Instant getRecoveryLeaseUntil() { return recoveryLeaseUntil; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    /** A purchase status is independent of the issued ticket state. */
    public void recordStatus(String status, String paymentReference, String lastErrorCode) {
        this.status = status;
        this.paymentReference = paymentReference;
        this.lastErrorCode = lastErrorCode;
    }

    public boolean acquireRecoveryLease(UUID token, Instant now, Instant until, int maxAttempts) {
        if (recoveryAttempts >= maxAttempts ||
                (recoveryLeaseUntil != null && recoveryLeaseUntil.isAfter(now))) {
            return false;
        }
        recoveryAttempts++;
        recoveryLeaseToken = token;
        recoveryLeaseUntil = until;
        return true;
    }

    public void releaseRecoveryLease(UUID token) {
        if (token.equals(recoveryLeaseToken)) {
            recoveryLeaseToken = null;
            recoveryLeaseUntil = null;
        }
    }
}
