package com.telegramcrm.backend.web.mapper;

import com.telegramcrm.backend.domain.MediaKind;
import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.service.ClientSummary;
import com.telegramcrm.backend.web.dto.ClientSummaryResponse;
import com.telegramcrm.backend.web.dto.MediaResponse;
import com.telegramcrm.backend.web.dto.MessageResponse;

/**
 * Traduce entidades y proyecciones de dominio a los DTOs de la API.
 * Sin estado, sin dependencias y sin lógica de negocio.
 */
public final class ConversationMapper {

    private ConversationMapper() {
    }

    public static MessageResponse toMessageResponse(Message message) {
        MediaResponse media = message.getMedia() == null ? null
                : new MediaResponse(
                        message.getMedia().getId(),
                        MediaKind.fromMimeType(message.getMedia().getMimeType()),
                        message.getMedia().getFileName(),
                        message.getMedia().getMimeType(),
                        message.getMedia().getSizeBytes(),
                        "/api/v1/media/" + message.getMedia().getId());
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
                message.getDeletedAt(),
                media);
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
