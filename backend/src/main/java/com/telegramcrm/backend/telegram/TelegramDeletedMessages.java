package com.telegramcrm.backend.telegram;

import java.util.List;

public record TelegramDeletedMessages(
        String businessConnectionId,
        long chatId,
        List<Long> messageIds) {
}
