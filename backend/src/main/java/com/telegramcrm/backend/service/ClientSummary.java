package com.telegramcrm.backend.service;

import com.telegramcrm.backend.domain.ConversationChannel;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Proyección de dominio con los datos agregados de una conversación.
 * La construye la consulta de {@code ClientRepository}.
 */
public record ClientSummary(
        UUID id,
        String name,
        Long telegramChatId,
        long unreadCount,
        OffsetDateTime lastMessageAt,
        ConversationChannel channel,
        boolean canReply,
        String origin,
        String contactPhone) {
}
