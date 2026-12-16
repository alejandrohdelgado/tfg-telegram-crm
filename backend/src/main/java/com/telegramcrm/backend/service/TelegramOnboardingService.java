package com.telegramcrm.backend.service;

import com.telegramcrm.backend.config.TelegramProperties;
import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.telegram.TelegramBotApiClient;
import com.telegramcrm.backend.telegram.TelegramProfile;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TelegramOnboardingService {

    private static final int MAX_NAME_LENGTH = 200;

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
        Optional<Client> existing = clientService.findByTelegramChatId(chatId);
        Client client = existing.orElseGet(
                () -> clientService.createClient(chatId, displayName(chatId, profile)));
        if (startCommand || existing.isEmpty()) {
            botApiClient.sendWelcome(chatId, properties.welcomeMessage());
        }
        return client;
    }

    static String displayName(long chatId, TelegramProfile profile) {
        String fullName = Stream.of(profile.firstName(), profile.lastName())
                .filter(part -> part != null && !part.isBlank())
                .map(String::trim)
                .collect(Collectors.joining(" "));
        String name = !fullName.isBlank() ? fullName
                : profile.username() != null && !profile.username().isBlank()
                        ? profile.username().trim()
                        : "Cliente " + chatId;
        return name.length() > MAX_NAME_LENGTH ? name.substring(0, MAX_NAME_LENGTH) : name;
    }
}
