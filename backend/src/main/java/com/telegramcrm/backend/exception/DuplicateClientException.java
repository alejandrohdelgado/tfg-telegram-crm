package com.telegramcrm.backend.exception;

public class DuplicateClientException extends RuntimeException {

    public DuplicateClientException(Long telegramChatId) {
        super("Ya existe un cliente con telegram_chat_id " + telegramChatId);
    }
}
