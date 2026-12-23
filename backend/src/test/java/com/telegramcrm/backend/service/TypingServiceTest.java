package com.telegramcrm.backend.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.telegramcrm.backend.domain.BusinessConnection;
import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.exception.BusinessReplyNotAllowedException;
import com.telegramcrm.backend.service.business.BusinessConnectionService;
import com.telegramcrm.backend.telegram.TelegramBotApiClient;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class TypingServiceTest {

    @Autowired
    private TypingService service;

    @Autowired
    private ClientService clientService;

    @Autowired
    private MessageService messageService;

    @Autowired
    private BusinessConnectionService connectionService;

    @MockitoBean
    private TelegramBotApiClient botApiClient;

    @MockitoBean
    private Clock clock;

    @BeforeEach
    void setUp() {
        when(clock.instant()).thenReturn(Instant.parse("2026-12-22T12:00:00Z"));
        when(clock.getZone()).thenReturn(ZoneOffset.UTC);
    }

    private Client botClient(long chatId) {
        return clientService.createClient(chatId, "Ana");
    }

    @Test
    void sendsTypingForBotClient() {
        Client client = botClient(7501L);

        service.notifyTyping(client.getId());

        verify(botApiClient).sendChatAction(7501L, "typing");
    }

    @Test
    void throttlesRepeatedNotifications() {
        Client client = botClient(7511L);

        service.notifyTyping(client.getId());
        service.notifyTyping(client.getId());

        verify(botApiClient, times(1)).sendChatAction(7511L, "typing");
    }

    @Test
    void sendsTypingAfterTheInterval() {
        Client client = botClient(7512L);
        service.notifyTyping(client.getId());
        when(clock.instant()).thenReturn(Instant.parse("2026-12-22T12:00:05Z"));

        service.notifyTyping(client.getId());

        verify(botApiClient, times(2)).sendChatAction(7512L, "typing");
    }

    @Test
    void sendsBusinessTypingInsideTheWindow() {
        BusinessConnection connection = connectionService.upsert(
                "business-1", 555L, "asesor", true, true);
        Client business = clientService.findOrCreateBusinessClient(
                connection, 7502L, "Luis");
        messageService.recordClientMessage(business.getId(), "Hola");

        service.notifyTyping(business.getId());

        verify(botApiClient).sendBusinessChatAction("business-1", 7502L, "typing");
    }

    @Test
    void rejectsBusinessTypingOutsideTheWindow() {
        BusinessConnection connection = connectionService.upsert(
                "business-1", 555L, "asesor", true, true);
        Client business = clientService.findOrCreateBusinessClient(
                connection, 7503L, "Luis");

        assertThatThrownBy(() -> service.notifyTyping(business.getId()))
                .isInstanceOf(BusinessReplyNotAllowedException.class);
        verify(botApiClient, never()).sendBusinessChatAction(any(), anyLong(), any());
    }

    @Test
    void swallowsTelegramFailures() {
        Client client = botClient(7504L);
        when(botApiClient.sendChatAction(7504L, "typing"))
                .thenThrow(new IllegalStateException("caído"));

        assertThatCode(() -> service.notifyTyping(client.getId()))
                .doesNotThrowAnyException();
    }
}
