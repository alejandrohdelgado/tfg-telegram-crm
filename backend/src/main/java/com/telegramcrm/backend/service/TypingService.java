package com.telegramcrm.backend.service;

import com.telegramcrm.backend.config.TypingProperties;
import com.telegramcrm.backend.domain.BusinessConnection;
import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.ConversationChannel;
import com.telegramcrm.backend.service.business.BusinessReplyPolicy;
import com.telegramcrm.backend.telegram.TelegramBotApiClient;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TypingService {

    private static final Logger log = LoggerFactory.getLogger(TypingService.class);

    private final Map<UUID, Instant> lastSent = new ConcurrentHashMap<>();
    private final ClientService clientService;
    private final BusinessReplyPolicy businessReplyPolicy;
    private final TelegramBotApiClient botApiClient;
    private final TypingProperties properties;
    private final Clock clock;

    public TypingService(
            ClientService clientService,
            BusinessReplyPolicy businessReplyPolicy,
            TelegramBotApiClient botApiClient,
            TypingProperties properties,
            Clock clock) {
        this.clientService = clientService;
        this.businessReplyPolicy = businessReplyPolicy;
        this.botApiClient = botApiClient;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public void notifyTyping(UUID clientId) {
        Client client = clientService.getById(clientId);
        Instant now = clock.instant();
        Instant previous = lastSent.get(clientId);
        if (previous != null
                && previous.plusMillis(properties.minIntervalMs()).isAfter(now)) {
            return;
        }
        lastSent.put(clientId, now);

        boolean business = client.getChannel() == ConversationChannel.BUSINESS;
        BusinessConnection connection = business
                ? client.getBusinessConnection()
                : null;
        if (business) {
            businessReplyPolicy.requireCanReply(connection, clientId);
        }
        try {
            if (business) {
                botApiClient.sendBusinessChatAction(
                        connection.getBusinessConnectionId(),
                        client.getTelegramChatId(),
                        "typing");
            } else {
                botApiClient.sendChatAction(client.getTelegramChatId(), "typing");
            }
        } catch (RuntimeException ex) {
            log.warn("No se pudo enviar la acción de escritura: {}",
                    ex.getClass().getName());
        }
    }
}
