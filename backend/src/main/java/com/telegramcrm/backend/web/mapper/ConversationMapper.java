package com.telegramcrm.backend.web.mapper;

import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.service.ClientSummary;
import com.telegramcrm.backend.web.dto.ClientSummaryResponse;
import com.telegramcrm.backend.web.dto.MessageResponse;

/**
 * Traduce entidades y proyecciones de dominio a los DTOs de la API.
 * Sin estado, sin dependencias y sin lógica de negocio.
 */
public final class ConversationMapper {

    private ConversationMapper() {
    }

    public static MessageResponse toMessageResponse(Message message) {
        return new MessageResponse(
                message.getId(),
                message.getClient().getId(),
                message.getSender(),
                message.getContent(),
                message.getDeliveryStatus(),
                message.isReadByAdvisor(),
                message.isReadByClient(),
                message.getCreatedAt(),
                message.getSentAt(),
                message.getDeliveredAt(),
                message.getReadAt(),
                message.getDeletedAt());
    }

    public static ClientSummaryResponse toClientSummaryResponse(ClientSummary summary) {
        return new ClientSummaryResponse(
                summary.id(),
                summary.name(),
                summary.telegramChatId(),
                summary.unreadCount(),
                summary.lastMessageAt(),
                summary.channel(),
                summary.canReply(),
                summary.origin(),
                summary.contactPhone());
    }
}
