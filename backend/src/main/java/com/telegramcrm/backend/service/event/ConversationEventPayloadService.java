package com.telegramcrm.backend.service.event;

import com.telegramcrm.backend.domain.ConversationChannel;
import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.domain.MessageSender;
import com.telegramcrm.backend.exception.ResourceNotFoundException;
import com.telegramcrm.backend.repository.ClientRepository;
import com.telegramcrm.backend.repository.MessageRepository;
import com.telegramcrm.backend.service.ClientSummary;
import com.telegramcrm.backend.service.business.BusinessReplyPolicy;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Carga el mensaje y el resumen actualizado del cliente en una transacción de
 * lectura propia. Se usa después del commit, cuando la transacción original ya
 * está cerrada.
 */
@Service
public class ConversationEventPayloadService {

    private final MessageRepository messageRepository;
    private final ClientRepository clientRepository;
    private final Clock clock;

    public ConversationEventPayloadService(
            MessageRepository messageRepository,
            ClientRepository clientRepository,
            Clock clock) {
        this.messageRepository = messageRepository;
        this.clientRepository = clientRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public MessageEventData load(UUID messageId) {
        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe un mensaje con id " + messageId));
        UUID clientId = message.getClient().getId();
        ClientSummary client = clientRepository
                .findClientSummaryById(
                        clientId,
                        MessageSender.CLIENT,
                        OffsetDateTime.now(clock)
                                .minus(BusinessReplyPolicy.REPLY_WINDOW),
                        ConversationChannel.BOT)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe un cliente con id " + clientId));
        return new MessageEventData(message, client);
    }
}
