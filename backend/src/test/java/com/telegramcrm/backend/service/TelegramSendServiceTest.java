package com.telegramcrm.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.telegramcrm.backend.domain.BusinessConnection;
import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.domain.MessageDeliveryStatus;
import com.telegramcrm.backend.repository.MessageRetryRepository;
import com.telegramcrm.backend.service.business.BusinessConnectionService;
import com.telegramcrm.backend.service.event.MessageDeliveryStatusChangedEvent;
import com.telegramcrm.backend.telegram.TelegramApiResponse;
import com.telegramcrm.backend.telegram.TelegramBotApiClient;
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
class TelegramSendServiceTest {

    @Autowired
    private TelegramSendService sendService;

    @Autowired
    private ClientService clientService;

    @Autowired
    private MessageService messageService;

    @Autowired
    private MessageRetryRepository retryRepository;

    @Autowired
    private MessageRetryService retryService;

    @Autowired
    private BusinessConnectionService connectionService;

    @Autowired
    private ApplicationEvents events;

    @MockitoBean
    private TelegramBotApiClient botApiClient;

    @Test
    void marksAdvisorMessageAsSent() {
        Client client = clientService.createClient(940001L, "Ana");
        Message message = messageService.recordAdvisorMessage(client.getId(), "Hola");
        when(botApiClient.sendMessage(940001L, "Hola"))
                .thenReturn(new TelegramApiResponse(true, null, null, null));

        sendService.sendIfAdvisor(message.getId());

        Message updated = messageService.getConversation(client.getId()).getFirst();
        assertThat(updated.getDeliveryStatus()).isEqualTo(MessageDeliveryStatus.SENT);
        assertThat(updated.getSentAt()).isNotNull();
        assertThat(retryRepository.findById(message.getId())).isEmpty();
        assertThat(events.stream(MessageDeliveryStatusChangedEvent.class)).hasSize(1);
    }

    @Test
    void keepsPendingWhenTelegramFails() {
        Client client = clientService.createClient(940002L, "Ana");
        Message message = messageService.recordAdvisorMessage(client.getId(), "Hola");
        when(botApiClient.sendMessage(940002L, "Hola"))
                .thenThrow(new IllegalStateException("Telegram caído"));

        sendService.sendIfAdvisor(message.getId());

        Message updated = messageService.getConversation(client.getId()).getFirst();
        assertThat(updated.getDeliveryStatus()).isEqualTo(MessageDeliveryStatus.PENDING);
        assertThat(updated.getSentAt()).isNull();
        assertThat(retryRepository.findById(message.getId()).orElseThrow()
                .getCycleAttemptCount()).isEqualTo(1);
    }

    @Test
    void ignoresClientMessages() {
        Client client = clientService.createClient(940003L, "Ana");
        Message message = messageService.recordClientMessage(client.getId(), "Hola");

        sendService.sendIfAdvisor(message.getId());

        verifyNoInteractions(botApiClient);
    }

    @Test
    void manualRetryResetsFailedAdvisorMessage() {
        Client client = clientService.createClient(940004L, "Ana");
        Message message = messageService.recordAdvisorMessage(client.getId(), "Hola");
        messageService.updateDeliveryStatus(message.getId(), MessageDeliveryStatus.FAILED);
        for (int i = 0; i < 5; i++) {
            retryService.recordFailure(message.getId(), "500", 0);
        }

        Message retried = sendService.retryManually(message.getId());

        assertThat(retried.getDeliveryStatus()).isEqualTo(MessageDeliveryStatus.PENDING);
        var state = retryRepository.findById(message.getId()).orElseThrow();
        assertThat(state.getCycleAttemptCount()).isZero();
        assertThat(state.getCycleStatus()).isEqualTo("PENDING");
        assertThat(state.getNextAttemptAt()).isNotNull();
        assertThat(events.stream(MessageDeliveryStatusChangedEvent.class)).hasSize(1);
    }

    @Test
    void sendsBusinessAdvisorMessageThroughBusinessConnection() {
        BusinessConnection connection = connectionService.upsert(
                "business-1", 555L, "asesor", true, true);
        Client client = clientService.findOrCreateBusinessClient(
                connection, 940006L, "Ana");
        messageService.recordClientMessage(client.getId(), "Consulta");
        Message message = messageService.recordAdvisorMessage(
                client.getId(), "Respuesta");
        when(botApiClient.sendBusinessMessage(
                "business-1", 940006L, "Respuesta"))
                .thenReturn(new TelegramApiResponse(true, null, null, null));

        sendService.sendIfAdvisor(message.getId());

        Message updated = messageService.getConversation(client.getId())
                .stream()
                .filter(candidate -> candidate.getId().equals(message.getId()))
                .findFirst()
                .orElseThrow();
        assertThat(updated.getDeliveryStatus())
                .isEqualTo(MessageDeliveryStatus.SENT);
    }

    @Test
    void manualRetryRejectsNonFailedMessage() {
        Client client = clientService.createClient(940005L, "Ana");
        Message message = messageService.recordAdvisorMessage(client.getId(), "Hola");

        assertThatThrownBy(() -> sendService.retryManually(message.getId()))
                .isInstanceOf(IllegalStateException.class);
    }
}
