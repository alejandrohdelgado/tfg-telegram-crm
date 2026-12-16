package com.telegramcrm.backend.web.telegram;

import com.fasterxml.jackson.annotation.JsonProperty;

public final class TelegramWebhookDtos {

    private TelegramWebhookDtos() {
    }

    public record TelegramUpdateRequest(
            @JsonProperty("update_id") Long updateId,
            TelegramMessageRequest message) {
    }

    public record TelegramMessageRequest(
            @JsonProperty("message_id") Long messageId,
            TelegramChatRequest chat,
            @JsonProperty("from") TelegramUserRequest from,
            String text) {
    }

    public record TelegramChatRequest(Long id, String type) {
    }

    public record TelegramUserRequest(
            @JsonProperty("first_name") String firstName,
            @JsonProperty("last_name") String lastName,
            String username) {
    }
}
