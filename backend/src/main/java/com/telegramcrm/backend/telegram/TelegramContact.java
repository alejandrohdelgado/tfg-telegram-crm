package com.telegramcrm.backend.telegram;

public record TelegramContact(
        long chatId,
        long fromId,
        String businessConnectionId,
        Long contactUserId,
        String phoneNumber,
        TelegramProfile profile) {
}
