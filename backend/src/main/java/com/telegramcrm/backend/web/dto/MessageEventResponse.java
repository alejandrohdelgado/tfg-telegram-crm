package com.telegramcrm.backend.web.dto;

/**
 * Payload de los eventos SSE `message.created` y `message.read`.
 */
public record MessageEventResponse(MessageResponse message, ClientSummaryResponse client) {
}
