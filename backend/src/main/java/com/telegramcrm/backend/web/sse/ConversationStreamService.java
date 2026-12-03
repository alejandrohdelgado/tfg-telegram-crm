package com.telegramcrm.backend.web.sse;

import com.telegramcrm.backend.exception.SnapshotUnavailableException;
import com.telegramcrm.backend.service.ClientService;
import com.telegramcrm.backend.service.event.ConversationEventBroadcaster;
import com.telegramcrm.backend.service.event.SseSubscriber;
import com.telegramcrm.backend.web.dto.ClientSummaryResponse;
import com.telegramcrm.backend.web.mapper.ConversationMapper;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Abre el stream de una conexión: registra al suscriptor antes de consultar el
 * estado para no perder cambios y envía el snapshot como primer evento.
 */
@Service
public class ConversationStreamService {

    private final ClientService clientService;
    private final ConversationEventBroadcaster broadcaster;

    public ConversationStreamService(
            ClientService clientService, ConversationEventBroadcaster broadcaster) {
        this.clientService = clientService;
        this.broadcaster = broadcaster;
    }

    public SseEmitter open(SseEmitter emitter) {
        SseSubscriber subscriber = broadcaster.register(emitter);
        try {
            List<ClientSummaryResponse> snapshot = clientService.listSummaries().stream()
                    .map(ConversationMapper::toClientSummaryResponse)
                    .toList();
            subscriber.start(snapshot);
            return emitter;
        } catch (RuntimeException ex) {
            broadcaster.unregister(subscriber);
            throw new SnapshotUnavailableException("No se pudo construir el snapshot del panel", ex);
        }
    }
}
