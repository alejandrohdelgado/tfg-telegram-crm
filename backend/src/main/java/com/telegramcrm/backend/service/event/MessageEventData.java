package com.telegramcrm.backend.service.event;

import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.service.ClientSummary;

/**
 * Datos de dominio que necesita un evento de mensaje. El listener los traduce
 * a DTOs antes de difundirlos.
 */
public record MessageEventData(Message message, ClientSummary client) {
}
