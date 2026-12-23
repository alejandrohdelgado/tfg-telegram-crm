package com.telegramcrm.backend.service;

import com.telegramcrm.backend.config.TelegramProperties;
import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.telegram.TelegramBotApiClient;
import com.telegramcrm.backend.telegram.TelegramDisplayName;
import com.telegramcrm.backend.telegram.TelegramProfile;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TelegramOnboardingService {

    private final ClientService clientService;
    private final TelegramBotApiClient botApiClient;
    private final TelegramProperties properties;

    public TelegramOnboardingService(
            ClientService clientService,
            TelegramBotApiClient botApiClient,
            TelegramProperties properties) {
        this.clientService = clientService;
        this.botApiClient = botApiClient;
        this.properties = properties;
    }

    @Transactional
    public Client onboard(long chatId, TelegramProfile profile, boolean startCommand) {
        return onboard(chatId, profile, startCommand, null);
    }

    @Transactional
    public Client onboard(
            long chatId, TelegramProfile profile, boolean startCommand, String origin) {
        Optional<Client> existing = clientService.findByTelegramChatId(chatId);
        Client client = existing
                .map(current -> clientService.keepOrSetOrigin(current, origin))
                .orElseGet(() -> clientService.createClient(
                        chatId, displayName(chatId, profile), origin));
        if (startCommand || existing.isEmpty()) {
            botApiClient.sendWelcome(chatId, properties.welcomeMessage());
        }
        return client;
    }

    static String displayName(long chatId, TelegramProfile profile) {
        return TelegramDisplayName.of(chatId, profile);
    }
}
