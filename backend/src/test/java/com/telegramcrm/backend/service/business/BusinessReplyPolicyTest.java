package com.telegramcrm.backend.service.business;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.telegramcrm.backend.domain.BusinessConnection;
import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.domain.MessageSender;
import com.telegramcrm.backend.exception.BusinessReplyNotAllowedException;
import com.telegramcrm.backend.repository.MessageRepository;
import com.telegramcrm.backend.service.ClientService;
import com.telegramcrm.backend.service.MessageService;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class BusinessReplyPolicyTest {

    @Autowired
    private BusinessReplyPolicy policy;

    @Autowired
    private BusinessConnectionService connectionService;

    @Autowired
    private ClientService clientService;

    @Autowired
    private MessageService messageService;

    @Autowired
    private MessageRepository messageRepository;

    @MockitoBean
    private Clock clock;

    private BusinessConnection connection;

    @BeforeEach
    void setUp() {
        when(clock.instant()).thenReturn(Instant.parse("2026-12-17T12:00:00Z"));
        when(clock.getZone()).thenReturn(ZoneOffset.UTC);
        connection = connectionService.upsert(
                "business-1", 555L, "asesor", true, true);
    }

    private Client businessClient(long chatId) {
        return clientService.findOrCreateBusinessClient(connection, chatId, "Ana");
    }

    private void storeClientMessage(Client client, String createdAt) {
        Message message = new Message(client, MessageSender.CLIENT, "Hola");
        ReflectionTestUtils.setField(
                message, "createdAt", OffsetDateTime.parse(createdAt));
        messageRepository.save(message);
    }

    @Test
    void allowsReplyInsideTheWindow() {
        Client client = businessClient(7101L);
        storeClientMessage(client, "2026-12-17T11:00:00Z");

        assertThat(policy.canReply(connection, client.getId())).isTrue();
    }

    @Test
    void rejectsReplyOutsideTheWindow() {
        Client client = businessClient(7102L);
        storeClientMessage(client, "2026-12-15T10:00:00Z");

        assertThat(policy.canReply(connection, client.getId())).isFalse();
    }

    @Test
    void rejectsReplyWithoutPermission() {
        BusinessConnection disabled = connectionService.upsert(
                "business-1", 555L, "asesor", true, false);
        Client client = businessClient(7103L);
        storeClientMessage(client, "2026-12-17T11:00:00Z");

        assertThat(policy.canReply(disabled, client.getId())).isFalse();
    }

    @Test
    void rejectsReplyWithoutClientMessages() {
        Client client = businessClient(7104L);

        assertThat(policy.canReply(connection, client.getId())).isFalse();
    }

    @Test
    void messageServiceBlocksClosedWindowAndStoresNothing() {
        Client client = businessClient(7105L);

        assertThatThrownBy(() ->
                messageService.recordAdvisorMessage(client.getId(), "Respuesta"))
                .isInstanceOf(BusinessReplyNotAllowedException.class);
        assertThat(messageService.getConversation(client.getId())).isEmpty();
    }

    @Test
    void messageServiceAllowsOpenWindow() {
        Client client = businessClient(7106L);
        storeClientMessage(client, "2026-12-17T11:00:00Z");

        Message saved = messageService.recordAdvisorMessage(
                client.getId(), "Respuesta");

        assertThat(saved.getId()).isNotNull();
    }
}
