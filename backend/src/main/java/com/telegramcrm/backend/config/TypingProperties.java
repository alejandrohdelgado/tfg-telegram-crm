package com.telegramcrm.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.typing")
public record TypingProperties(long minIntervalMs) {

    public TypingProperties {
        if (minIntervalMs <= 0) {
            minIntervalMs = 4000;
        }
    }
}
