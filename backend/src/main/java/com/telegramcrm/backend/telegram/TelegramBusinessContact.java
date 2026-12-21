package com.telegramcrm.backend.telegram;

public record TelegramBusinessContact(
        String businessConnectionId,
        long chatId,
        long fromId,
        Long messageId,
        String text,
        TelegramProfile profile) {
}
