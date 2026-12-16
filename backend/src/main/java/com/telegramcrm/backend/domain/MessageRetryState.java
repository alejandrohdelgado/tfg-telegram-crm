package com.telegramcrm.backend.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Entity
@Table(name = "message_retry_states")
public class MessageRetryState {

    @Id
    @Column(name = "message_id", nullable = false)
    private UUID messageId;

    @Column(name = "cycle_attempt_count", nullable = false)
    private int cycleAttemptCount;

    @Column(name = "last_attempt_at")
    private OffsetDateTime lastAttemptAt;

    @Column(name = "next_attempt_at")
    private OffsetDateTime nextAttemptAt;

    @Column(name = "last_error_code", length = 64)
    private String lastErrorCode;

    @Column(name = "cycle_status", nullable = false, length = 32)
    private String cycleStatus = "PENDING";

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected MessageRetryState() {
    }

    public MessageRetryState(UUID messageId) {
        this.messageId = messageId;
    }

    @PrePersist
    void onCreate() {
        OffsetDateTime now = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
    }

    public void recordAttempt(
            OffsetDateTime attemptedAt, OffsetDateTime nextAttemptAt, String errorCode) {
        this.cycleAttemptCount++;
        this.lastAttemptAt = attemptedAt;
        this.nextAttemptAt = nextAttemptAt;
        this.lastErrorCode = errorCode;
        this.cycleStatus = "PENDING";
    }

    public void markSent() {
        this.cycleStatus = "SENT";
        this.nextAttemptAt = null;
        this.lastErrorCode = null;
    }

    public void markFailed() {
        this.cycleStatus = "FAILED";
        this.nextAttemptAt = null;
    }

    public void resetCycle(OffsetDateTime now) {
        this.cycleAttemptCount = 0;
        this.cycleStatus = "PENDING";
        this.nextAttemptAt = now;
        this.lastErrorCode = null;
    }

    public UUID getMessageId() {
        return messageId;
    }

    public int getCycleAttemptCount() {
        return cycleAttemptCount;
    }

    public OffsetDateTime getNextAttemptAt() {
        return nextAttemptAt;
    }

    public String getCycleStatus() {
        return cycleStatus;
    }
}
