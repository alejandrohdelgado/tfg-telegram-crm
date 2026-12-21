package com.telegramcrm.backend.web.telegram;

import com.fasterxml.jackson.annotation.JsonProperty;

public final class TelegramWebhookDtos {

    private TelegramWebhookDtos() {
    }

    public record TelegramUpdateRequest(
            @JsonProperty("update_id") Long updateId,
            TelegramMessageRequest message,
            @JsonProperty("business_connection") TelegramBusinessConnectionRequest businessConnection,
            @JsonProperty("business_message") TelegramBusinessMessageRequest businessMessage,
            @JsonProperty("deleted_business_messages") TelegramDeletedBusinessMessagesRequest deletedBusinessMessages) {
    }

    public record TelegramDeletedBusinessMessagesRequest(
            @JsonProperty("business_connection_id") String businessConnectionId,
            TelegramChatRequest chat,
            @JsonProperty("message_ids") java.util.List<Long> messageIds) {
    }

    public record TelegramBusinessMessageRequest(
            @JsonProperty("message_id") Long messageId,
            @JsonProperty("business_connection_id") String businessConnectionId,
            TelegramChatRequest chat,
            @JsonProperty("from") TelegramUserRequest from,
            String text) {
    }

    public record TelegramBusinessConnectionRequest(
            String id,
            TelegramUserRequest user,
            @JsonProperty("user_chat_id") Long userChatId,
            @JsonProperty("is_enabled") Boolean isEnabled,
            @JsonProperty("can_reply") Boolean canReply) {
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
            Long id,
            @JsonProperty("first_name") String firstName,
            @JsonProperty("last_name") String lastName,
            String username) {
    }
}
