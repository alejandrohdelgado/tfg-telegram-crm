package com.telegramcrm.backend.telegram;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TelegramApiResponse(
        boolean ok,
        @JsonProperty("error_code") Integer errorCode,
        String description,
        Parameters parameters) {

    public record Parameters(
            @JsonProperty("retry_after") Integer retryAfter) {
    }
}
