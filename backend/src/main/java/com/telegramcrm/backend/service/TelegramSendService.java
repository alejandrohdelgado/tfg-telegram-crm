package com.telegramcrm.backend.service;

import com.telegramcrm.backend.domain.ConversationChannel;
import com.telegramcrm.backend.domain.MediaFile;
import com.telegramcrm.backend.domain.MediaKind;
import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.domain.MessageDeliveryStatus;
import com.telegramcrm.backend.domain.MessageSender;
import com.telegramcrm.backend.exception.ResourceNotFoundException;
import com.telegramcrm.backend.repository.MessageRepository;
import com.telegramcrm.backend.service.event.MessageDeliveryStatusChangedEvent;
import com.telegramcrm.backend.service.media.MediaStorageService;
import com.telegramcrm.backend.telegram.TelegramApiResponse;
import com.telegramcrm.backend.telegram.TelegramBotApiClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TelegramSendService {

    private static final Logger log = LoggerFactory.getLogger(TelegramSendService.class);

    private final MessageRepository messageRepository;
    private final TelegramBotApiClient botApiClient;
    private final MessageRetryService retryService;
    private final ApplicationEventPublisher eventPublisher;
    private final MediaStorageService mediaStorage;

    public TelegramSendService(
            MessageRepository messageRepository,
            TelegramBotApiClient botApiClient,
            MessageRetryService retryService,
            ApplicationEventPublisher eventPublisher,
            MediaStorageService mediaStorage) {
        this.messageRepository = messageRepository;
        this.botApiClient = botApiClient;
        this.retryService = retryService;
        this.eventPublisher = eventPublisher;
        this.mediaStorage = mediaStorage;
    }

    @Transactional
    public void sendIfAdvisor(UUID messageId) {
        Message message = messageRepository.findById(messageId).orElse(null);
        if (message == null
                || message.getSender() != MessageSender.ADVISOR
                || message.getDeliveryStatus() != MessageDeliveryStatus.PENDING) {
            return;
        }
        try {
            TelegramApiResponse response = send(message);
            if (response != null && response.ok()) {
                message.setDeliveryStatus(MessageDeliveryStatus.SENT);
                message.setSentAt(OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS));
                messageRepository.save(message);
                retryService.recordSuccess(messageId);
                eventPublisher.publishEvent(new MessageDeliveryStatusChangedEvent(messageId));
            } else if (response != null) {
                retryService.recordFailure(
                        messageId,
                        response.errorCode() != null
                                ? String.valueOf(response.errorCode())
                                : "UNKNOWN",
                        response.parameters() != null
                                ? response.parameters().retryAfter()
                                : null);
            }
        } catch (RuntimeException ex) {
            log.warn("Envío a Telegram fallido: {}", ex.getClass().getName());
            retryService.recordFailure(messageId, "EXCEPTION", null);
        }
    }

    private TelegramApiResponse send(Message message) {
        if (message.getMedia() != null) {
            MediaFile media = message.getMedia();
            Path file = mediaStorage.resolve(media.getStoragePath());
            if (!Files.isRegularFile(file)) {
                throw new IllegalStateException("El archivo del medio no está disponible");
            }
            String businessId =
                    message.getClient().getChannel() == ConversationChannel.BUSINESS
                            ? message.getClient().getBusinessConnection()
                                    .getBusinessConnectionId()
                            : null;
            return botApiClient.sendMedia(
                    MediaKind.fromMimeType(media.getMimeType()),
                    message.getClient().getTelegramChatId(),
                    businessId,
                    file,
                    media.getFileName(),
                    message.getContent());
        }
        if (message.getClient().getChannel() == ConversationChannel.BUSINESS) {
            return botApiClient.sendBusinessMessage(
                    message.getClient().getBusinessConnection()
                            .getBusinessConnectionId(),
                    message.getClient().getTelegramChatId(),
                    message.getContent());
        }
        return botApiClient.sendMessage(
                message.getClient().getTelegramChatId(), message.getContent());
    }

    @Transactional
    public Message retryManually(UUID messageId) {
        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe un mensaje con id " + messageId));
        if (message.getSender() != MessageSender.ADVISOR
                || message.getDeliveryStatus() != MessageDeliveryStatus.FAILED) {
            throw new IllegalStateException(
                    "Solo se puede reintentar un mensaje fallido del asesor");
        }
        retryService.resetCycle(messageId);
        message.setDeliveryStatus(MessageDeliveryStatus.PENDING);
        Message saved = messageRepository.save(message);
        eventPublisher.publishEvent(new MessageDeliveryStatusChangedEvent(messageId));
        return saved;
    }
}
