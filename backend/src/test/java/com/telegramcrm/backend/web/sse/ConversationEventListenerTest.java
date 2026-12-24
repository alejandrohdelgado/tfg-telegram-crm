package com.telegramcrm.backend.web.sse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.ConversationChannel;
import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.domain.MessageSender;
import com.telegramcrm.backend.service.ClientSummary;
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
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
class ConversationEventListenerTest {

    @Autowired
    private ApplicationEventPublisher publisher;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @MockitoBean
    private ConversationEventBroadcaster broadcaster;

    @MockitoBean
    private ConversationEventPayloadService payloadService;

    private UUID messageId;

    @BeforeEach
    void setUp() {
        messageId = UUID.randomUUID();
        when(payloadService.load(messageId)).thenReturn(eventData());
    }

    @Test
    void committedMessageCreationBroadcastsMessageEvent() {
        transactionTemplate.executeWithoutResult(
                status -> publisher.publishEvent(new MessageCreatedEvent(messageId)));

        MessageEventResponse payload = capturedPayload(SseEventNames.MESSAGE_CREATED);
        assertThat(payload.message().content()).isEqualTo("Hola");
        assertThat(payload.client().name()).isEqualTo("Ana");
        assertThat(payload.client().unreadCount()).isEqualTo(3);
    }

    @Test
    void committedMessageReadBroadcastsReadEvent() {
        transactionTemplate.executeWithoutResult(
                status -> publisher.publishEvent(new MessageReadEvent(messageId)));

        capturedPayload(SseEventNames.MESSAGE_READ);
    }

    @Test
    void rolledBackTransactionDoesNotBroadcast() {
        transactionTemplate.executeWithoutResult(status -> {
            publisher.publishEvent(new MessageCreatedEvent(messageId));
            status.setRollbackOnly();
        });

        verify(broadcaster, never()).broadcast(any(), any());
    }

    @Test
    void payloadFailureIsLoggedWithoutBroadcastingOrPropagating() {
        when(payloadService.load(messageId)).thenThrow(new IllegalStateException("base de datos caída"));

        assertThatCode(() -> transactionTemplate.executeWithoutResult(
                status -> publisher.publishEvent(new MessageCreatedEvent(messageId))))
                .doesNotThrowAnyException();

        verify(broadcaster, never()).broadcast(any(), any());
    }

    @Test
    void committedDeliveryChangeBroadcastsDeliveryEvent() {
        transactionTemplate.executeWithoutResult(
                status -> publisher.publishEvent(new MessageDeliveryStatusChangedEvent(messageId)));

        capturedPayload(SseEventNames.MESSAGE_DELIVERY_CHANGED);
    }

    @Test
    void rolledBackDeliveryChangeDoesNotBroadcast() {
        transactionTemplate.executeWithoutResult(status -> {
            publisher.publishEvent(new MessageDeliveryStatusChangedEvent(messageId));
            status.setRollbackOnly();
        });

        verify(broadcaster, never()).broadcast(any(), any());
    }

    @Test
    void committedMessageDeletionBroadcastsDeletedEvent() {
        transactionTemplate.executeWithoutResult(
                status -> publisher.publishEvent(new MessageDeletedEvent(messageId)));

        capturedPayload(SseEventNames.MESSAGE_DELETED);
    }

    @Test
    void committedMirroredAdvisorMessageBroadcastsCreatedEvent() {
        transactionTemplate.executeWithoutResult(status ->
                publisher.publishEvent(new AdvisorMirroredMessageEvent(messageId)));

        capturedPayload(SseEventNames.MESSAGE_CREATED);
    }

    private MessageEventResponse capturedPayload(String eventName) {
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(broadcaster).broadcast(eq(eventName), captor.capture());
        return (MessageEventResponse) captor.getValue();
    }

    private static MessageEventData eventData() {
        Client client = new Client(42L, "Ana");
        Message message = new Message(client, MessageSender.CLIENT, "Hola");
        return new MessageEventData(
                message,
                new ClientSummary(UUID.randomUUID(), "Ana", 42L, 3,
                        OffsetDateTime.now(), ConversationChannel.BOT, true,
                        null, null));
    }
}
