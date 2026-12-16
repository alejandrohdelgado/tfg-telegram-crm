package com.telegramcrm.backend.service;

import com.telegramcrm.backend.config.TelegramProperties;
import com.telegramcrm.backend.domain.MessageRetryState;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class MessageRetryScheduler {

    private final MessageRetryService retryService;
    private final TelegramSendService sendService;
    private final TelegramProperties properties;

    public MessageRetryScheduler(
            MessageRetryService retryService,
            TelegramSendService sendService,
            TelegramProperties properties) {
        this.retryService = retryService;
        this.sendService = sendService;
        this.properties = properties;
    }

    @Scheduled(fixedDelayString = "${app.telegram.retry-scan-interval-ms:5000}")
    public void scan() {
        if (properties.botToken() == null || properties.botToken().isBlank()) {
            return;
        }
        scanDueRetries();
    }

    public void scanDueRetries() {
        for (MessageRetryState state : retryService.findDue()) {
            if (state.getCycleAttemptCount() >= properties.retryMaxAttempts()) {
                retryService.markExhausted(state.getMessageId());
            } else {
                sendService.sendIfAdvisor(state.getMessageId());
            }
        }
    }
}
