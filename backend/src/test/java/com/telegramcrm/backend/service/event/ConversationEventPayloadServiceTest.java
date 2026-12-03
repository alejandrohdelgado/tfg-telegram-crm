package com.telegramcrm.backend.service.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.exception.ResourceNotFoundException;
import com.telegramcrm.backend.service.ClientService;
import com.telegramcrm.backend.service.MessageService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class ConversationEventPayloadServiceTest {

    @Autowired
    private ConversationEventPayloadService payloadService;

    @Autowired
    private ClientService clientService;

    @Autowired
    private MessageService messageService;

    @Test
    void loadsMessageAndUpdatedClientSummary() {
        Client client = clientService.createClient(910031L, "Cliente de payload");
        Message message = messageService.recordClientMessage(client.getId(), "Hola");

        MessageEventData data = payloadService.load(message.getId());

        assertThat(data.message().getId()).isEqualTo(message.getId());
        assertThat(data.message().getContent()).isEqualTo("Hola");
        assertThat(data.client().id()).isEqualTo(client.getId());
        assertThat(data.client().name()).isEqualTo("Cliente de payload");
        assertThat(data.client().unreadCount()).isEqualTo(1);
        assertThat(data.client().lastMessageAt()).isEqualTo(message.getCreatedAt());
    }

    @Test
    void advisorMessageUpdatesLastMessageWithoutIncreasingUnread() {
        Client client = clientService.createClient(910032L, "Cliente de asesor");
        Message message = messageService.recordAdvisorMessage(client.getId(), "Respuesta");

        MessageEventData data = payloadService.load(message.getId());

        assertThat(data.client().unreadCount()).isZero();
        assertThat(data.client().lastMessageAt()).isEqualTo(message.getCreatedAt());
    }

    @Test
    void rejectsUnknownMessage() {
        UUID unknown = UUID.randomUUID();

        assertThatThrownBy(() -> payloadService.load(unknown))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
