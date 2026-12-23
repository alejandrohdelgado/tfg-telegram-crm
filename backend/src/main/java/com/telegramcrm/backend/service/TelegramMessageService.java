package com.telegramcrm.backend.service;

import com.telegramcrm.backend.config.TelegramProperties;
import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.telegram.TelegramBotApiClient;
import com.telegramcrm.backend.telegram.TelegramIncomingMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TelegramMessageService {

    private static final Logger log = LoggerFactory.getLogger(TelegramMessageService.class);

    private final TelegramOnboardingService onboardingService;
    private final MessageService messageService;
    private final TelegramBotApiClient botApiClient;
    private final TelegramProperties properties;
    private final TelegramUpdateService updateService;
    private final DeepLinkService deepLinkService;

    public TelegramMessageService(
            TelegramOnboardingService onboardingService,
            MessageService messageService,
            TelegramBotApiClient botApiClient,
            TelegramProperties properties,
            TelegramUpdateService updateService,
            DeepLinkService deepLinkService) {
        this.onboardingService = onboardingService;
        this.messageService = messageService;
        this.botApiClient = botApiClient;
        this.properties = properties;
        this.updateService = updateService;
        this.deepLinkService = deepLinkService;
    }

    @Transactional
    public void handle(long updateId, TelegramIncomingMessage incoming) {
        String incomingText = incoming.text() == null ? null : incoming.text().trim();
        boolean startCommand = incomingText != null && incomingText.startsWith("/start");
        String origin = deepLinkService.parseStartPayload(incomingText).orElse(null);
        Client client = onboardingService.onboard(
                incoming.chatId(), incoming.profile(), startCommand, origin);
        if (startCommand) {
            updateService.markProcessed(updateId, "START");
            return;
        }
        if (incomingText == null || incomingText.isBlank()) {
            sendSafely(incoming.chatId(), properties.unsupportedMessage());
            updateService.markProcessed(updateId, "IGNORED");
            return;
        }
        String text = incomingText;
        if (text.length() > 4096) {
            sendSafely(incoming.chatId(), properties.unsupportedMessage());
            updateService.markProcessed(updateId, "IGNORED");
            return;
        }
        messageService.recordClientMessage(client.getId(), text);
        sendSafely(incoming.chatId(), properties.confirmationMessage());
        updateService.markProcessed(updateId, "PROCESSED");
    }

    private void sendSafely(long chatId, String text) {
        try {
            botApiClient.sendMessage(chatId, text);
        } catch (RuntimeException ex) {
            log.warn("No se pudo responder al cliente: {}", ex.getClass().getName());
        }
    }
}
