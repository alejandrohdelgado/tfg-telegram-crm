package com.telegramcrm.backend.service.business;

import com.telegramcrm.backend.domain.BusinessConnection;
import com.telegramcrm.backend.domain.ConversationChannel;
import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.repository.MessageRepository;
import com.telegramcrm.backend.telegram.TelegramBotApiClient;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BusinessReadReceiptService {

    private static final Logger log =
            LoggerFactory.getLogger(BusinessReadReceiptService.class);

    private final MessageRepository messageRepository;
    private final TelegramBotApiClient botApiClient;

    public BusinessReadReceiptService(
            MessageRepository messageRepository,
            TelegramBotApiClient botApiClient) {
        this.messageRepository = messageRepository;
        this.botApiClient = botApiClient;
    }

    @Transactional
    public void sendReceipt(UUID messageId) {
        Message message = messageRepository.findById(messageId).orElse(null);
        if (message == null
                || message.getClient().getChannel() != ConversationChannel.BUSINESS) {
            return;
        }
        BusinessConnection connection = message.getClient().getBusinessConnection();
        if (connection == null
                || !connection.isCanReadMessages()
                || message.getTelegramMessageId() == null) {
            return;
        }
        try {
            botApiClient.readBusinessMessage(
                    connection.getBusinessConnectionId(),
                    message.getClient().getTelegramChatId(),
                    message.getTelegramMessageId());
        } catch (RuntimeException ex) {
            log.warn("No se pudo marcar como leído en Business: {}",
                    ex.getClass().getName());
        }
    }
}
