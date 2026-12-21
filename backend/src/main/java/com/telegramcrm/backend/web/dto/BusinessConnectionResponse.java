package com.telegramcrm.backend.web.dto;

import com.telegramcrm.backend.domain.BusinessConnection;
import java.time.OffsetDateTime;

public record BusinessConnectionResponse(
        String businessConnectionId,
        String username,
        boolean enabled,
        boolean canReply,
        boolean canReadMessages,
        OffsetDateTime updatedAt) {

    public static BusinessConnectionResponse from(BusinessConnection connection) {
        return new BusinessConnectionResponse(
                connection.getBusinessConnectionId(),
                connection.getUsername(),
                connection.isEnabled(),
                connection.isCanReply(),
                connection.isCanReadMessages(),
                connection.getUpdatedAt());
    }
}
