package com.metroisjustabus.ticketing.catalogue;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Ticket category and the current fare used to claim new purchases. */
@Entity
@Table(name = "ticket_types")
public class TicketType {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "code", nullable = false, unique = true, length = 40)
    private String code;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "price_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal priceAmount;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "currency_code", nullable = false, length = 3, columnDefinition = "char(3)")
    private String currencyCode;

    @Column(name = "journey_limit")
    private Integer journeyLimit;

    @Column(name = "validity_policy", nullable = false, length = 64)
    private String validityPolicy;

    @Column(name = "is_available", nullable = false)
    private boolean available = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected TicketType() {
        // Required by JPA.
    }

    public TicketType(String code, String name, BigDecimal priceAmount, String currencyCode,
                      Integer journeyLimit, String validityPolicy, boolean available) {
        this.code = code;
        this.name = name;
        this.priceAmount = priceAmount;
        this.currencyCode = currencyCode;
        this.journeyLimit = journeyLimit;
        this.validityPolicy = validityPolicy;
        this.available = available;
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
    public String getCode() { return code; }
    public String getName() { return name; }
    public BigDecimal getPriceAmount() { return priceAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public Integer getJourneyLimit() { return journeyLimit; }
    public String getValidityPolicy() { return validityPolicy; }
    public boolean isAvailable() { return available; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    void editCatalogueFields(String displayName, BigDecimal price, Boolean availableForPurchase) {
        if (displayName != null) {
            name = displayName;
        }
        if (price != null) {
            priceAmount = price;
        }
        if (availableForPurchase != null) {
            available = availableForPurchase;
        }
    }
}
