package com.metroisjustabus.notifications.inbox;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notifications", indexes = {
    @Index(name = "idx_notifications_passenger", columnList = "passenger_id, created_at"),
    @Index(name = "idx_notifications_unread", columnList = "passenger_id")
})
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "passenger_id", nullable = false, updatable = false)
    private UUID passengerId;

    @Column(name = "event_id", nullable = false, updatable = false)
    private UUID eventId;

    @Column(name = "event_type", nullable = false, updatable = false, length = 50)
    private String eventType;

    @Column(name = "channel", nullable = false, updatable = false, length = 20)
    private String channel;

    @Column(name = "title", nullable = false, updatable = false)
    private String title;

    @Column(name = "body", nullable = false, updatable = false, columnDefinition = "TEXT")
    private String body;

    @Column(name = "read_at")
    private Instant readAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Notification() { }

    public Notification(UUID passengerId, UUID eventId, String eventType, String channel,
                        String title, String body) {
        this.passengerId = passengerId;
        this.eventId = eventId;
        this.eventType = eventType;
        this.channel = channel;
        this.title = title;
        this.body = body;
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
        if (updatedAt == null) updatedAt = Instant.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getPassengerId() { return passengerId; }
    public UUID getEventId() { return eventId; }
    public String getEventType() { return eventType; }
    public String getChannel() { return channel; }
    public String getTitle() { return title; }
    public String getBody() { return body; }
    public Instant getReadAt() { return readAt; }
    public void setReadAt(Instant readAt) { this.readAt = readAt; }
    public Instant getCreatedAt() { return createdAt; }
}
