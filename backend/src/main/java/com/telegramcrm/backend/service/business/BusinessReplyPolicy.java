package com.telegramcrm.backend.service.business;

import com.telegramcrm.backend.domain.BusinessConnection;
import com.telegramcrm.backend.domain.MessageSender;
import com.telegramcrm.backend.exception.BusinessReplyNotAllowedException;
import com.telegramcrm.backend.repository.MessageRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class BusinessReplyPolicy {

    public static final Duration REPLY_WINDOW = Duration.ofHours(24);

    private final MessageRepository messageRepository;
    private final Clock clock;

    public BusinessReplyPolicy(
            MessageRepository messageRepository,
            Clock clock) {
        this.messageRepository = messageRepository;
        this.clock = clock;
    }

    public boolean canReply(BusinessConnection connection, UUID clientId) {
        if (connection == null || !connection.isEnabled() || !connection.isCanReply()) {
            return false;
        }
        return messageRepository
                .findFirstByClientIdAndSenderOrderByCreatedAtDesc(
                        clientId, MessageSender.CLIENT)
                .map(message -> message.getCreatedAt()
                        .isAfter(OffsetDateTime.now(clock).minus(REPLY_WINDOW)))
                .orElse(false);
    }

    public void requireCanReply(BusinessConnection connection, UUID clientId) {
        if (!canReply(connection, clientId)) {
            throw new BusinessReplyNotAllowedException(
                    "la conexión no está habilitada, no permite responder "
                            + "o la ventana de 24 h está cerrada");
        }
    }
}
