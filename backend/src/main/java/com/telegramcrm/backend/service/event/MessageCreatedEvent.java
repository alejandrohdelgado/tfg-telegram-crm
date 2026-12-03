package com.telegramcrm.backend.service.event;

import java.util.UUID;

/**
 * Evento de dominio publicado cuando se confirma un mensaje nuevo.
 * La difusión real se hace después del commit.
 */
public record MessageCreatedEvent(UUID messageId) {
}
