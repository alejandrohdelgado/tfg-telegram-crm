package com.telegramcrm.backend.service.event;

import java.util.UUID;

/**
 * Evento de dominio publicado cuando cambia el estado de entrega de un
 * mensaje. La difusión SSE se hace después del commit.
 */
public record MessageDeliveryStatusChangedEvent(UUID messageId) {
}
