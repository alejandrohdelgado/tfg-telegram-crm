package com.telegramcrm.backend.service.business;

import com.telegramcrm.backend.config.TelegramProperties;
import com.telegramcrm.backend.domain.BusinessConnection;
import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.service.ClientService;
import com.telegramcrm.backend.service.MessageService;
import com.telegramcrm.backend.service.TelegramUpdateService;
import com.telegramcrm.backend.telegram.TelegramBotApiClient;
import com.telegramcrm.backend.telegram.TelegramBusinessContact;
import com.telegramcrm.backend.telegram.TelegramDisplayName;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BusinessMessageService {

    private final BusinessConnectionService connectionService;
    private final ClientService clientService;
    private final MessageService messageService;
    private final TelegramUpdateService updateService;
    private final TelegramBotApiClient botApiClient;
    private final TelegramProperties properties;

    public BusinessMessageService(
            BusinessConnectionService connectionService,
            ClientService clientService,
            MessageService messageService,
            TelegramUpdateService updateService,
            TelegramBotApiClient botApiClient,
            TelegramProperties properties) {
        this.connectionService = connectionService;
        this.clientService = clientService;
        this.messageService = messageService;
        this.updateService = updateService;
        this.botApiClient = botApiClient;
        this.properties = properties;
    }

    @Transactional
    public void handle(long updateId, TelegramBusinessContact incoming) {
        BusinessConnection connection =
                connectionService.resolve(incoming.businessConnectionId());
        if (incoming.fromId() == connection.getUserId()) {
            String advisorText =
                    incoming.text() == null ? null : incoming.text().trim();
            if (advisorText != null
                    && !advisorText.isBlank()
                    && advisorText.length() <= 4096) {
                Client advisorClient = clientService.findOrCreateBusinessClient(
                        connection,
                        incoming.chatId(),
                        TelegramDisplayName.of(incoming.chatId(), incoming.profile()));
                messageService.recordMirroredAdvisorMessage(
                        advisorClient.getId(), advisorText);
                updateService.markProcessed(updateId, "ADVISOR_MIRRORED");
            } else {
                updateService.markProcessed(updateId, "IGNORED_ADVISOR");
            }
            return;
        }
        String text = incoming.text() == null ? null : incoming.text().trim();
        if ("/start".equals(text)) {
            clientService.findOrCreateBusinessClient(
                    connection,
                    incoming.chatId(),
                    TelegramDisplayName.of(incoming.chatId(), incoming.profile()));
            botApiClient.sendBusinessWelcome(
                    connection.getBusinessConnectionId(),
                    incoming.chatId(),
                    properties.welcomeMessage());
            updateService.markProcessed(updateId, "START");
            return;
        }
        if (text == null || text.isBlank() || text.length() > 4096) {
            updateService.markProcessed(updateId, "IGNORED");
            return;
        }
        Client client = clientService.findOrCreateBusinessClient(
                connection,
                incoming.chatId(),
                TelegramDisplayName.of(incoming.chatId(), incoming.profile()));
        Message saved = messageService.recordClientMessage(client.getId(), text);
        saved.setTelegramMessageId(incoming.messageId());
        updateService.markProcessed(updateId, "PROCESSED");
    }
}
