package com.telegramcrm.backend.telegram;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TelegramFileResponse(
        boolean ok,
        @JsonProperty("error_code") Integer errorCode,
        String description,
        TelegramFile result) {
}
