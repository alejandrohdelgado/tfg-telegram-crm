package com.telegramcrm.backend.web.sse;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.telegramcrm.backend.domain.BusinessConnection;
import com.telegramcrm.backend.service.business.BusinessConnectionService;
import com.telegramcrm.backend.service.event.BusinessConnectionChangedEvent;
import com.telegramcrm.backend.service.event.ConversationEventBroadcaster;
import com.telegramcrm.backend.service.event.SseEventNames;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
class BusinessConnectionEventListenerTest {

    @Autowired
    private ApplicationEventPublisher publisher;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @MockitoBean
    private BusinessConnectionService connectionService;

    @MockitoBean
    private ConversationEventBroadcaster broadcaster;

    private final UUID connectionId = UUID.randomUUID();

    @Test
    void committedConnectionChangeIsBroadcast() {
        when(connectionService.findById(connectionId)).thenReturn(Optional.of(
                new BusinessConnection("business-1", 555L, "asesor")));

        transactionTemplate.executeWithoutResult(status ->
                publisher.publishEvent(new BusinessConnectionChangedEvent(connectionId)));

        verify(broadcaster).broadcast(
                eq(SseEventNames.BUSINESS_CONNECTION_CHANGED), any());
    }

    @Test
    void rolledBackConnectionChangeIsNotBroadcast() {
        transactionTemplate.executeWithoutResult(status -> {
            publisher.publishEvent(new BusinessConnectionChangedEvent(connectionId));
            status.setRollbackOnly();
        });

        verify(broadcaster, never()).broadcast(any(), any());
    }
}
