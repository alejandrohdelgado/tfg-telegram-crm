package com.telegramcrm.backend.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(name = "business_connections")
public class BusinessConnection {

    @Id
    @GeneratedValue
    @UuidGenerator
    private UUID id;

    @Column(name = "business_connection_id", nullable = false, unique = true, length = 64)
    private String businessConnectionId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "username", length = 255)
    private String username;

    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    @Column(name = "can_reply", nullable = false)
    private boolean canReply;

    @Column(name = "can_read_messages", nullable = false)
    private boolean canReadMessages;

    @Column(name = "connected_at", nullable = false, updatable = false)
    private OffsetDateTime connectedAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected BusinessConnection() {
    }

    public BusinessConnection(String businessConnectionId, Long userId, String username) {
        this.businessConnectionId = businessConnectionId;
        this.userId = userId;
        this.username = username;
    }

    @PrePersist
    void onCreate() {
        OffsetDateTime now = OffsetDateTime.now();
        if (connectedAt == null) {
            connectedAt = now;
        }
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = OffsetDateTime.now();
    }

    public void updatePermissions(boolean enabled, boolean canReply, boolean canReadMessages) {
        this.enabled = enabled;
        this.canReply = canReply;
        this.canReadMessages = canReadMessages;
    }

    public UUID getId() {
        return id;
    }

    public String getBusinessConnectionId() {
        return businessConnectionId;
    }

    public Long getUserId() {
        return userId;
    }

    public String getUsername() {
        return username;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isCanReply() {
        return canReply;
    }

    public boolean isCanReadMessages() {
        return canReadMessages;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
