package com.telegramcrm.backend.web.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Resumen de una conversación tal y como lo consume el panel.
 */
public record ClientSummaryResponse(
        UUID id,
        String name,
        Long telegramChatId,
        long unreadCount,
        OffsetDateTime lastMessageAt) {
}
