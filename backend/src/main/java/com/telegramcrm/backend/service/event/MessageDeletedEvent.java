package com.telegramcrm.backend.service.event;

import java.util.UUID;

public record MessageDeletedEvent(UUID messageId) {
}
