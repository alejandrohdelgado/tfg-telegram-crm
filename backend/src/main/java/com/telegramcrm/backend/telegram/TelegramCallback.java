package com.telegramcrm.backend.telegram;

public record TelegramCallback(
        String callbackQueryId,
        long chatId,
        long fromId,
        String businessConnectionId,
        String data,
        TelegramProfile profile) {
}
