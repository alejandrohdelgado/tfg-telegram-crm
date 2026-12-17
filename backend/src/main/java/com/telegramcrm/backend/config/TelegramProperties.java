package com.telegramcrm.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.telegram")
public record TelegramProperties(
        String botToken,
        String webhookSecret,
        String apiBaseUrl,
        String welcomeMessage,
        String confirmationMessage,
        String unsupportedMessage,
        int retryMaxAttempts,
        long retryInitialDelayMs,
        long retryMaxDelayMs,
        long connectTimeoutMs,
        long readTimeoutMs) {
}
