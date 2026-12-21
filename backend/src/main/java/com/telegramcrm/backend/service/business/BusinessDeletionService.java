package com.telegramcrm.backend.service.business;

import com.telegramcrm.backend.domain.BusinessConnection;
import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.repository.MessageRepository;
import com.telegramcrm.backend.service.ClientService;
import com.telegramcrm.backend.service.event.MessageDeletedEvent;
import com.telegramcrm.backend.telegram.TelegramDeletedMessages;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BusinessDeletionService {

    private final BusinessConnectionService connectionService;
    private final ClientService clientService;
    private final MessageRepository messageRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    public BusinessDeletionService(
            BusinessConnectionService connectionService,
            ClientService clientService,
            MessageRepository messageRepository,
            ApplicationEventPublisher eventPublisher,
            Clock clock) {
        this.connectionService = connectionService;
        this.clientService = clientService;
        this.messageRepository = messageRepository;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Transactional
    public void markDeleted(TelegramDeletedMessages incoming) {
        if (incoming.messageIds() == null || incoming.messageIds().isEmpty()) {
            return;
        }
        BusinessConnection connection =
                connectionService.resolve(incoming.businessConnectionId());
        Client client = clientService
                .findBusinessClient(incoming.chatId(), connection.getId())
                .orElse(null);
        if (client == null) {
            return;
        }
        OffsetDateTime now = OffsetDateTime.now(clock).truncatedTo(ChronoUnit.MICROS);
        for (Message message : messageRepository.findByClientIdAndTelegramMessageIdIn(
                client.getId(), incoming.messageIds())) {
            message.markDeleted(now);
            eventPublisher.publishEvent(new MessageDeletedEvent(message.getId()));
        }
    }
}
