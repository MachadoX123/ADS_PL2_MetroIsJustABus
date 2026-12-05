package com.metroisjustabus.notifications.event;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "dead_letter_queue")
public class DeadLetterEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "notification_id", nullable = false)
    private UUID notificationId;

    @Column(name = "channel", nullable = false, length = 20)
    private String channel;

    @Column(name = "failure_reason", nullable = false, columnDefinition = "TEXT")
    private String failureReason;

    @Column(name = "failed_at", nullable = false)
    private Instant failedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public DeadLetterEntry() { }

    public DeadLetterEntry(UUID notificationId, String channel, String failureReason) {
        this.notificationId = notificationId;
        this.channel = channel;
        this.failureReason = failureReason;
        this.failedAt = Instant.now();
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getNotificationId() { return notificationId; }
    public String getChannel() { return channel; }
    public String getFailureReason() { return failureReason; }
}
