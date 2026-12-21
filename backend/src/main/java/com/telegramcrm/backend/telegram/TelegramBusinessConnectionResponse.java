package com.telegramcrm.backend.telegram;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TelegramBusinessConnectionResponse(
        boolean ok,
        @JsonProperty("error_code") Integer errorCode,
        String description,
        TelegramBusinessConnection result) {
}
