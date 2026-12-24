package com.telegramcrm.backend.service.event;

import java.util.UUID;

/**
 * Mensaje que el asesor envió desde su propia cuenta Business. Solo se
 * difunde al panel; no debe reenviarse por el bot.
 */
public record AdvisorMirroredMessageEvent(UUID messageId) {
}
