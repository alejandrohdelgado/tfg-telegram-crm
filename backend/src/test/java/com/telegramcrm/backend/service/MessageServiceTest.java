package com.telegramcrm.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.domain.MessageDeliveryStatus;
import com.telegramcrm.backend.domain.MessageSender;
import com.telegramcrm.backend.service.event.MessageCreatedEvent;
import com.telegramcrm.backend.service.event.MessageReadEvent;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
@RecordApplicationEvents
class MessageServiceTest {

    @Autowired
    private MessageService messageService;

    @Autowired
    private ClientService clientService;

    @Autowired
    private ApplicationEvents events;

    private Client client;

    @BeforeEach
    void setUp() {
        client = clientService.createClient(910001L, "Cliente de pruebas");
    }

    @Test
    void recordClientMessageStoresDeliveredUnreadByAdvisor() {
        Message message = messageService.recordClientMessage(client.getId(), "  Hola, necesito ayuda  ");

        assertThat(message.getId()).isNotNull();
        assertThat(message.getSender()).isEqualTo(MessageSender.CLIENT);
        assertThat(message.getContent()).isEqualTo("Hola, necesito ayuda");
        assertThat(message.getDeliveryStatus()).isEqualTo(MessageDeliveryStatus.DELIVERED);
        assertThat(message.isReadByAdvisor()).isFalse();
        assertThat(message.isReadByClient()).isFalse();
        assertThat(message.getDeliveredAt()).isNotNull();
    }

    @Test
    void recordAdvisorMessageStoresPending() {
        Message message = messageService.recordAdvisorMessage(client.getId(), "Le atiendo enseguida");

        assertThat(message.getSender()).isEqualTo(MessageSender.ADVISOR);
        assertThat(message.getDeliveryStatus()).isEqualTo(MessageDeliveryStatus.PENDING);
        assertThat(message.isReadByClient()).isFalse();
    }

    @Test
    void recordClientMessagePublishesCreatedEvent() {
        Message message = messageService.recordClientMessage(client.getId(), "Hola");

        assertThat(events.stream(MessageCreatedEvent.class).toList())
                .extracting(MessageCreatedEvent::messageId)
                .containsExactly(message.getId());
    }

    @Test
    void recordAdvisorMessagePublishesCreatedEvent() {
        Message message = messageService.recordAdvisorMessage(client.getId(), "Respuesta");

        assertThat(events.stream(MessageCreatedEvent.class).toList())
                .extracting(MessageCreatedEvent::messageId)
                .containsExactly(message.getId());
    }

    @Test
    void markReadByAdvisorPublishesReadEventOnlyOnFirstChange() {
        Message message = messageService.recordClientMessage(client.getId(), "Mensaje");

        messageService.markReadByAdvisor(message.getId());
        messageService.markReadByAdvisor(message.getId());

        assertThat(events.stream(MessageReadEvent.class).toList())
                .extracting(MessageReadEvent::messageId)
                .containsExactly(message.getId());
    }

    @Test
    void markReadByAdvisorDoesNotPublishReadEventForAdvisorMessage() {
        Message message = messageService.recordAdvisorMessage(client.getId(), "Respuesta");

        assertThatThrownBy(() -> messageService.markReadByAdvisor(message.getId()))
                .isInstanceOf(IllegalStateException.class);

        assertThat(events.stream(MessageReadEvent.class).toList()).isEmpty();
    }

    @Test
    void markReadByAdvisorDoesNotPublishReadEventForUnknownMessage() {
        assertThatThrownBy(() -> messageService.markReadByAdvisor(java.util.UUID.randomUUID()))
                .isInstanceOf(com.telegramcrm.backend.exception.ResourceNotFoundException.class);

        assertThat(events.stream(MessageReadEvent.class).toList()).isEmpty();
    }

    @Test
    void getConversationReturnsMessagesInOrder() {
        messageService.recordClientMessage(client.getId(), "Primero");
        messageService.recordAdvisorMessage(client.getId(), "Segundo");
        messageService.recordClientMessage(client.getId(), "Tercero");

        List<Message> conversation = messageService.getConversation(client.getId());

        assertThat(conversation).hasSize(3);
        assertThat(conversation).extracting(Message::getContent)
                .containsExactlyInAnyOrder("Primero", "Segundo", "Tercero");
        // El contrato ordena por createdAt y, a igualdad, por id. Tres altas
        // consecutivas pueden compartir microsegundo, por lo que no se exige
        // el orden de inserción sino el orden determinista del contrato.
        // PostgreSQL ordena uuid por bytes sin signo; el hex de toString()
        // reproduce ese orden, mientras UUID.compareTo compara con signo.
        Comparator<Message> contractOrder = Comparator
                .comparing(Message::getCreatedAt)
                .thenComparing(message -> message.getId().toString());
        assertThat(conversation).isSortedAccordingTo(contractOrder);
    }

    @Test
    void markReadByAdvisorUpdatesFlagsAndStatus() {
        Message message = messageService.recordClientMessage(client.getId(), "Mensaje");

        Message read = messageService.markReadByAdvisor(message.getId());

        assertThat(read.isReadByAdvisor()).isTrue();
        assertThat(read.getDeliveryStatus()).isEqualTo(MessageDeliveryStatus.READ);
        assertThat(read.getReadAt()).isNotNull();
    }

    @Test
    void markReadByAdvisorRejectsAdvisorMessages() {
        Message message = messageService.recordAdvisorMessage(client.getId(), "Respuesta");

        assertThatThrownBy(() -> messageService.markReadByAdvisor(message.getId()))
                .isInstanceOf(IllegalStateException.class);

        assertThat(message.isReadByAdvisor()).isFalse();
        assertThat(message.getDeliveryStatus()).isEqualTo(MessageDeliveryStatus.PENDING);
        assertThat(message.getReadAt()).isNull();
    }

    @Test
    void markReadByAdvisorIsIdempotent() {
        Message message = messageService.recordClientMessage(client.getId(), "Mensaje");
        messageService.markReadByAdvisor(message.getId());
        OffsetDateTime originalReadAt =
                OffsetDateTime.of(2026, 12, 1, 9, 0, 0, 0, ZoneOffset.UTC);
        message.setReadAt(originalReadAt);

        Message readAgain = messageService.markReadByAdvisor(message.getId());

        assertThat(readAgain.isReadByAdvisor()).isTrue();
        assertThat(readAgain.getDeliveryStatus()).isEqualTo(MessageDeliveryStatus.READ);
        assertThat(readAgain.getReadAt()).isEqualTo(originalReadAt);
    }

    @Test
    void markReadByAdvisorRejectsUnknownMessage() {
        assertThatThrownBy(() -> messageService.markReadByAdvisor(java.util.UUID.randomUUID()))
                .isInstanceOf(com.telegramcrm.backend.exception.ResourceNotFoundException.class);
    }

    @Test
    void markReadByClientUpdatesFlagsAndStatus() {
        Message message = messageService.recordAdvisorMessage(client.getId(), "Respuesta");

        Message read = messageService.markReadByClient(message.getId());

        assertThat(read.isReadByClient()).isTrue();
        assertThat(read.getDeliveryStatus()).isEqualTo(MessageDeliveryStatus.READ);
        assertThat(read.getReadAt()).isNotNull();
    }

    @Test
    void countUnreadForAdvisorCountsOnlyClientMessages() {
        messageService.recordClientMessage(client.getId(), "Uno");
        messageService.recordClientMessage(client.getId(), "Dos");
        messageService.recordAdvisorMessage(client.getId(), "Respuesta del asesor");

        assertThat(messageService.countUnreadForAdvisor(client.getId())).isEqualTo(2);
        assertThat(messageService.countUnreadForClient(client.getId())).isEqualTo(1);
    }

    @Test
    void recordClientMessageRejectsBlankContent() {
        assertThatThrownBy(() -> messageService.recordClientMessage(client.getId(), "   "))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(events.stream(MessageCreatedEvent.class).toList()).isEmpty();
    }

    @Test
    void recordClientMessageRejectsUnknownClient() {
        assertThatThrownBy(() -> messageService.recordClientMessage(
                java.util.UUID.randomUUID(), "Hola"))
                .isInstanceOf(com.telegramcrm.backend.exception.ResourceNotFoundException.class);

        assertThat(events.stream(MessageCreatedEvent.class).toList()).isEmpty();
    }

    @Test
    void getConversationReturnsEmptyListForClientWithoutMessages() {
        assertThat(messageService.getConversation(client.getId())).isEmpty();
    }

    @Test
    void getConversationRejectsUnknownClient() {
        assertThatThrownBy(() -> messageService.getConversation(java.util.UUID.randomUUID()))
                .isInstanceOf(com.telegramcrm.backend.exception.ResourceNotFoundException.class);
    }

    @Test
    void recordAdvisorMessageTrimsContent() {
        Message message = messageService.recordAdvisorMessage(client.getId(), "  Respuesta  ");

        assertThat(message.getContent()).isEqualTo("Respuesta");
    }

    @Test
    void recordAdvisorMessageAcceptsExactly4096CharactersAfterTrim() {
        String content = "  " + "a".repeat(4096) + "  ";

        Message message = messageService.recordAdvisorMessage(client.getId(), content);

        assertThat(message.getContent()).hasSize(4096);
    }

    @Test
    void recordAdvisorMessageRejectsContentOver4096CharactersAfterTrim() {
        String content = "  " + "a".repeat(4097) + "  ";

        assertThatThrownBy(() -> messageService.recordAdvisorMessage(client.getId(), content))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(events.stream(MessageCreatedEvent.class).toList()).isEmpty();
    }
}
