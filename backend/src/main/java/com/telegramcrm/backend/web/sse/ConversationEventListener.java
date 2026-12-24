package com.telegramcrm.backend.web.sse;

import com.telegramcrm.backend.service.event.ConversationEventBroadcaster;
import com.telegramcrm.backend.service.event.ConversationEventPayloadService;
import com.telegramcrm.backend.service.event.AdvisorMirroredMessageEvent;
import com.telegramcrm.backend.service.event.MessageCreatedEvent;
import com.telegramcrm.backend.service.event.MessageDeletedEvent;
import com.telegramcrm.backend.service.event.MessageDeliveryStatusChangedEvent;
import com.telegramcrm.backend.service.event.MessageEventData;
import com.telegramcrm.backend.service.event.MessageReadEvent;
import com.telegramcrm.backend.service.event.SseEventNames;
import com.telegramcrm.backend.web.dto.MessageEventResponse;
import com.telegramcrm.backend.web.mapper.ConversationMapper;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Traduce los eventos de dominio en eventos SSE después de confirmar la
 * transacción. Si el payload no se puede cargar, no se difunde nada y solo se
 * registra el tipo de error.
 */
@Component
public class ConversationEventListener {

    private static final Logger log = LoggerFactory.getLogger(ConversationEventListener.class);

    private final ConversationEventPayloadService payloadService;
    private final ConversationEventBroadcaster broadcaster;

    public ConversationEventListener(
            ConversationEventPayloadService payloadService,
            ConversationEventBroadcaster broadcaster) {
        this.payloadService = payloadService;
        this.broadcaster = broadcaster;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onMessageCreated(MessageCreatedEvent event) {
        broadcast(SseEventNames.MESSAGE_CREATED, event.messageId());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onMirroredAdvisorMessage(AdvisorMirroredMessageEvent event) {
        broadcast(SseEventNames.MESSAGE_CREATED, event.messageId());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onMessageRead(MessageReadEvent event) {
        broadcast(SseEventNames.MESSAGE_READ, event.messageId());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onDeliveryChanged(MessageDeliveryStatusChangedEvent event) {
        broadcast(SseEventNames.MESSAGE_DELIVERY_CHANGED, event.messageId());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onMessageDeleted(MessageDeletedEvent event) {
        broadcast(SseEventNames.MESSAGE_DELETED, event.messageId());
    }

    private void broadcast(String eventName, UUID messageId) {
        try {
            MessageEventData data = payloadService.load(messageId);
            MessageEventResponse payload = new MessageEventResponse(
                    ConversationMapper.toMessageResponse(data.message()),
                    ConversationMapper.toClientSummaryResponse(data.client()));
            broadcaster.broadcast(eventName, payload);
        } catch (RuntimeException ex) {
            log.warn("No se pudo difundir el evento SSE {}: {}", eventName, ex.getClass().getName());
        }
    }
}
