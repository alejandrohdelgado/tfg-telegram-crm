package com.telegramcrm.backend.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "telegram_updates")
public class TelegramUpdate {

    @Id
    @Column(name = "update_id", nullable = false)
    private Long updateId;

    @Column(name = "received_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime receivedAt;

    @Column(name = "processed_at")
    private OffsetDateTime processedAt;

    @Column(name = "outcome", length = 32)
    private String outcome;

    protected TelegramUpdate() {
    }

    public void markProcessed(OffsetDateTime processedAt, String outcome) {
        this.processedAt = processedAt;
        this.outcome = outcome;
    }

    public Long getUpdateId() {
        return updateId;
    }

    public OffsetDateTime getProcessedAt() {
        return processedAt;
    }

    public String getOutcome() {
        return outcome;
    }
}
