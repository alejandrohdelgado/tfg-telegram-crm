package com.telegramcrm.backend.telegram;

public record TelegramIncomingMessage(long chatId, String text, TelegramProfile profile) {
}
