package com.telegramcrm.backend.service.event;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import com.telegramcrm.backend.service.TelegramSendService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
class AdvisorMessageSendListenerTest {

    @Autowired
    private ApplicationEventPublisher publisher;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @MockitoBean
    private TelegramSendService sendService;

    private final UUID messageId = UUID.randomUUID();

    @Test
    void committedMessageCreationTriggersSend() {
        transactionTemplate.executeWithoutResult(
                status -> publisher.publishEvent(new MessageCreatedEvent(messageId)));

        verify(sendService, timeout(2000)).sendIfAdvisor(messageId);
    }

    @Test
    void mirroredAdvisorMessageIsNotResent() {
        transactionTemplate.executeWithoutResult(status ->
                publisher.publishEvent(new AdvisorMirroredMessageEvent(messageId)));

        verify(sendService, after(200).never()).sendIfAdvisor(any());
    }

    @Test
    void rolledBackTransactionDoesNotSend() {
        transactionTemplate.executeWithoutResult(status -> {
            publisher.publishEvent(new MessageCreatedEvent(messageId));
            status.setRollbackOnly();
        });

        verify(sendService, after(200).never()).sendIfAdvisor(any());
    }
}
