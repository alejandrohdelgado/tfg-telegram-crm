package com.telegramcrm.backend.service.event;

import java.util.UUID;

/**
 * Evento de dominio publicado cuando un mensaje de cliente pasa a leído
 * por el asesor por primera vez.
 */
public record MessageReadEvent(UUID messageId) {
}
