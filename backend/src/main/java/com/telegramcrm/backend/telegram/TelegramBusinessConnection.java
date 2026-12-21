package com.telegramcrm.backend.telegram;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TelegramBusinessConnection(
        String id,
        User user,
        @JsonProperty("user_chat_id") Long userChatId,
        @JsonProperty("is_enabled") boolean enabled,
        @JsonProperty("can_reply") Boolean canReply) {

    public record User(Long id, String username) {
    }
}
