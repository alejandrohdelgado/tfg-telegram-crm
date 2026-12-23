package com.telegramcrm.backend.web.dto;

import com.telegramcrm.backend.domain.MessageDeliveryStatus;
import com.telegramcrm.backend.domain.MessageSender;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Mensaje serializado para el panel. Nunca se expone la entidad JPA.
 */
public record MessageResponse(
        UUID id,
        UUID clientId,
        MessageSender sender,
        String content,
        MessageDeliveryStatus deliveryStatus,
        boolean readByAdvisor,
        boolean readByClient,
        OffsetDateTime createdAt,
        OffsetDateTime sentAt,
        OffsetDateTime deliveredAt,
        OffsetDateTime readAt,
        OffsetDateTime deletedAt,
        MediaResponse media) {
}
