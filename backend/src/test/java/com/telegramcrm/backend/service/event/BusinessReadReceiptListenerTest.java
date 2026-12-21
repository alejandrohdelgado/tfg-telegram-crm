package com.telegramcrm.backend.service.event;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import com.telegramcrm.backend.service.business.BusinessReadReceiptService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
class BusinessReadReceiptListenerTest {

    @Autowired
    private ApplicationEventPublisher publisher;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @MockitoBean
    private BusinessReadReceiptService receiptService;

    private final UUID messageId = UUID.randomUUID();

    @Test
    void committedReadTriggersReceipt() {
        transactionTemplate.executeWithoutResult(status ->
                publisher.publishEvent(new MessageReadEvent(messageId)));

        verify(receiptService, timeout(2000)).sendReceipt(messageId);
    }

    @Test
    void rolledBackReadDoesNotTriggerReceipt() {
        transactionTemplate.executeWithoutResult(status -> {
            publisher.publishEvent(new MessageReadEvent(messageId));
            status.setRollbackOnly();
        });

        verify(receiptService, after(200).never()).sendReceipt(any());
    }
}
