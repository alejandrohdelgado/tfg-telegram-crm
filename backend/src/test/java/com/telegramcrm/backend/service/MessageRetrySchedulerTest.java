package com.telegramcrm.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.domain.MessageDeliveryStatus;
import com.telegramcrm.backend.repository.MessageRetryRepository;
import com.telegramcrm.backend.service.event.MessageDeliveryStatusChangedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
@RecordApplicationEvents
class MessageRetrySchedulerTest {

    @Autowired
    private MessageRetryScheduler scheduler;

    @Autowired
    private MessageRetryService retryService;

    @Autowired
    private MessageRetryRepository retryRepository;

    @Autowired
    private ClientService clientService;

    @Autowired
    private MessageService messageService;

    @MockitoBean
    private TelegramSendService sendService;

    @Autowired
    private ApplicationEvents events;

    private Message message;

    @BeforeEach
    void setUp() {
        Client client = clientService.createClient(970001L, "Ana");
        message = messageService.recordAdvisorMessage(client.getId(), "Hola");
    }

    @Test
    void sendsDueRetriesBeforeLimit() {
        retryService.recordFailure(message.getId(), "500", 0);

        scheduler.scanDueRetries();

        verify(sendService).sendIfAdvisor(message.getId());
    }

    @Test
    void marksFailureWhenAttemptsExhausted() {
        for (int i = 0; i < 5; i++) {
            retryService.recordFailure(message.getId(), "500", 0);
        }

        scheduler.scanDueRetries();

        verify(sendService, never()).sendIfAdvisor(any());
        assertThat(retryRepository.findById(message.getId()).orElseThrow()
                .getCycleStatus()).isEqualTo("FAILED");
        assertThat(messageService.getConversation(message.getClient().getId()).getFirst()
                .getDeliveryStatus()).isEqualTo(MessageDeliveryStatus.FAILED);
        assertThat(events.stream(MessageDeliveryStatusChangedEvent.class)).hasSize(1);
    }

    @Test
    void ignoresRetriesNotYetDue() {
        retryService.recordFailure(message.getId(), "500", 3600);

        scheduler.scanDueRetries();

        verify(sendService, never()).sendIfAdvisor(any());
    }
}
