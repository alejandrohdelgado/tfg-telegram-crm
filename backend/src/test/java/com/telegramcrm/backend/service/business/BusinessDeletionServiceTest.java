package com.telegramcrm.backend.service.business;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.telegramcrm.backend.domain.BusinessConnection;
import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.service.ClientService;
import com.telegramcrm.backend.service.MessageService;
import com.telegramcrm.backend.service.event.MessageDeletedEvent;
import com.telegramcrm.backend.telegram.TelegramDeletedMessages;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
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
class BusinessDeletionServiceTest {

    @Autowired
    private BusinessDeletionService service;

    @Autowired
    private BusinessConnectionService connectionService;

    @Autowired
    private ClientService clientService;

    @Autowired
    private MessageService messageService;

    @Autowired
    private ApplicationEvents events;

    @MockitoBean
    private Clock clock;

    private Client client;

    @BeforeEach
    void setUp() {
        when(clock.instant()).thenReturn(Instant.parse("2026-12-17T12:00:00Z"));
        when(clock.getZone()).thenReturn(ZoneOffset.UTC);
        BusinessConnection connection = connectionService.upsert(
                "business-1", 555L, "asesor", true, true);
        client = clientService.findOrCreateBusinessClient(connection, 7301L, "Ana");
    }

    private Message stored(Long telegramId) {
        Message message = messageService.recordClientMessage(
                client.getId(), "Mensaje " + telegramId);
        message.setTelegramMessageId(telegramId);
        return message;
    }

    @Test
    void marksOnlyListedMessagesAsDeleted() {
        Message first = stored(11L);
        Message second = stored(12L);
        Message untouched = stored(13L);

        service.markDeleted(new TelegramDeletedMessages(
                "business-1", 7301L, List.of(11L, 12L)));

        assertThat(first.getDeletedAt()).isNotNull();
        assertThat(second.getDeletedAt()).isNotNull();
        assertThat(untouched.getDeletedAt()).isNull();
        assertThat(events.stream(MessageDeletedEvent.class)).hasSize(2);
    }
}
