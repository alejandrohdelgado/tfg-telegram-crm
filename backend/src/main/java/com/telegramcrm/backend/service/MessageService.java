package com.telegramcrm.backend.service;

import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.ConversationChannel;
import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.domain.MessageDeliveryStatus;
import com.telegramcrm.backend.domain.MessageSender;
import com.telegramcrm.backend.exception.ResourceNotFoundException;
import com.telegramcrm.backend.repository.ClientRepository;
import com.telegramcrm.backend.repository.MessageRepository;
import com.telegramcrm.backend.service.business.BusinessReplyPolicy;
import com.telegramcrm.backend.service.event.AdvisorMirroredMessageEvent;
import com.telegramcrm.backend.service.event.MessageCreatedEvent;
import com.telegramcrm.backend.service.event.MessageReadEvent;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MessageService {

    private final MessageRepository messageRepository;
    private final ClientRepository clientRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final BusinessReplyPolicy businessReplyPolicy;

    public MessageService(
            MessageRepository messageRepository,
            ClientRepository clientRepository,
            ApplicationEventPublisher eventPublisher,
            BusinessReplyPolicy businessReplyPolicy) {
        this.messageRepository = messageRepository;
        this.clientRepository = clientRepository;
        this.eventPublisher = eventPublisher;
        this.businessReplyPolicy = businessReplyPolicy;
    }

    @Transactional
    public Message recordClientMessage(UUID clientId, String content) {
        Message message = new Message(requireClient(clientId), MessageSender.CLIENT, requireContent(content));
        message.setDeliveryStatus(MessageDeliveryStatus.DELIVERED);
        message.setDeliveredAt(nowInDatabasePrecision());
        Message saved = messageRepository.save(message);
        eventPublisher.publishEvent(new MessageCreatedEvent(saved.getId()));
        return saved;
    }

    @Transactional
    public Message recordAdvisorMessage(UUID clientId, String content) {
        Client client = requireClient(clientId);
        if (client.getChannel() == ConversationChannel.BUSINESS) {
            businessReplyPolicy.requireCanReply(
                    client.getBusinessConnection(), clientId);
        }
        Message message = new Message(client, MessageSender.ADVISOR, requireContent(content));
        message.setDeliveryStatus(MessageDeliveryStatus.PENDING);
        Message saved = messageRepository.save(message);
        eventPublisher.publishEvent(new MessageCreatedEvent(saved.getId()));
        return saved;
    }

    @Transactional
    public Message recordMirroredAdvisorMessage(UUID clientId, String content) {
        Client client = requireClient(clientId);
        Message message = new Message(
                client, MessageSender.ADVISOR, requireContent(content));
        message.setDeliveryStatus(MessageDeliveryStatus.DELIVERED);
        message.setDeliveredAt(nowInDatabasePrecision());
        Message saved = messageRepository.save(message);
        eventPublisher.publishEvent(new AdvisorMirroredMessageEvent(saved.getId()));
        return saved;
    }

    @Transactional(readOnly = true)
    public List<Message> getConversation(UUID clientId) {
        requireClient(clientId);
        return messageRepository.findByClientIdOrderByCreatedAtAscIdAsc(clientId);
    }

    @Transactional
    public Message markReadByAdvisor(UUID messageId) {
        Message message = getMessage(messageId);
        if (message.getSender() == MessageSender.ADVISOR) {
            throw new IllegalStateException(
                    "Un mensaje del asesor no puede marcarse como leído por el asesor");
        }
        if (message.isReadByAdvisor()) {
            return message;
        }
        message.setReadByAdvisor(true);
        message.setDeliveryStatus(MessageDeliveryStatus.READ);
        message.setReadAt(nowInDatabasePrecision());
        Message saved = messageRepository.save(message);
        eventPublisher.publishEvent(new MessageReadEvent(saved.getId()));
        return saved;
    }

    @Transactional
    public Message markReadByClient(UUID messageId) {
        Message message = getMessage(messageId);
        message.setReadByClient(true);
        message.setDeliveryStatus(MessageDeliveryStatus.READ);
        message.setReadAt(nowInDatabasePrecision());
        return messageRepository.save(message);
    }

    @Transactional
    public Message updateDeliveryStatus(UUID messageId, MessageDeliveryStatus status) {
        Message message = getMessage(messageId);
        message.setDeliveryStatus(status);
        if (status == MessageDeliveryStatus.SENT && message.getSentAt() == null) {
            message.setSentAt(nowInDatabasePrecision());
        }
        if (status == MessageDeliveryStatus.DELIVERED && message.getDeliveredAt() == null) {
            message.setDeliveredAt(nowInDatabasePrecision());
        }
        return messageRepository.save(message);
    }

    @Transactional(readOnly = true)
    public long countUnreadForAdvisor(UUID clientId) {
        return messageRepository.countByClientIdAndSenderAndReadByAdvisorFalse(
                clientId, MessageSender.CLIENT);
    }

    @Transactional(readOnly = true)
    public long countUnreadForClient(UUID clientId) {
        return messageRepository.countByClientIdAndSenderAndReadByClientFalse(
                clientId, MessageSender.ADVISOR);
    }

    private Message getMessage(UUID messageId) {
        return messageRepository.findById(messageId)
                .orElseThrow(() -> new ResourceNotFoundException("No existe un mensaje con id " + messageId));
    }

    private Client requireClient(UUID clientId) {
        if (clientId == null) {
            throw new IllegalArgumentException("clientId es obligatorio");
        }
        return clientRepository.findById(clientId)
                .orElseThrow(() -> new ResourceNotFoundException("No existe un cliente con id " + clientId));
    }

    private String requireContent(String content) {
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("content es obligatorio");
        }
        String trimmed = content.trim();
        if (trimmed.length() > 4096) {
            throw new IllegalArgumentException("content no puede superar los 4096 caracteres");
        }
        return trimmed;
    }

    private static OffsetDateTime nowInDatabasePrecision() {
        return OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
    }
}
