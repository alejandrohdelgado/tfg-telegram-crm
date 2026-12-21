package com.telegramcrm.backend.web.sse;

import com.telegramcrm.backend.service.business.BusinessConnectionService;
import com.telegramcrm.backend.service.event.BusinessConnectionChangedEvent;
import com.telegramcrm.backend.service.event.ConversationEventBroadcaster;
import com.telegramcrm.backend.service.event.SseEventNames;
import com.telegramcrm.backend.web.dto.BusinessConnectionResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class BusinessConnectionEventListener {

    private static final Logger log =
            LoggerFactory.getLogger(BusinessConnectionEventListener.class);

    private final BusinessConnectionService connectionService;
    private final ConversationEventBroadcaster broadcaster;

    public BusinessConnectionEventListener(
            BusinessConnectionService connectionService,
            ConversationEventBroadcaster broadcaster) {
        this.connectionService = connectionService;
        this.broadcaster = broadcaster;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onConnectionChanged(BusinessConnectionChangedEvent event) {
        try {
            connectionService.findById(event.connectionId()).ifPresent(connection ->
                    broadcaster.broadcast(
                            SseEventNames.BUSINESS_CONNECTION_CHANGED,
                            BusinessConnectionResponse.from(connection)));
        } catch (RuntimeException ex) {
            log.warn("No se pudo difundir la conexión Business: {}",
                    ex.getClass().getName());
        }
    }
}
