package com.telegramcrm.backend.service.business;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.telegramcrm.backend.domain.BusinessConnection;
import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.repository.BusinessConnectionRepository;
import com.telegramcrm.backend.service.ClientService;
import com.telegramcrm.backend.service.MessageService;
import com.telegramcrm.backend.telegram.TelegramApiResponse;
import com.telegramcrm.backend.telegram.TelegramBotApiClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class BusinessReadReceiptServiceTest {

    @Autowired
    private BusinessReadReceiptService service;

    @Autowired
    private BusinessConnectionService connectionService;

    @Autowired
    private BusinessConnectionRepository connectionRepository;

    @Autowired
    private ClientService clientService;

    @Autowired
    private MessageService messageService;

    @MockitoBean
    private TelegramBotApiClient botApiClient;

    private BusinessConnection connection;

    @BeforeEach
    void setUp() {
        connection = connectionService.upsert(
                "business-1", 555L, "asesor", true, true);
    }

    private Message clientMessage(long chatId, Long telegramMessageId) {
        Client client = clientService.findOrCreateBusinessClient(
                connection, chatId, "Ana");
        Message message = messageService.recordClientMessage(client.getId(), "Hola");
        message.setTelegramMessageId(telegramMessageId);
        return message;
    }

    @Test
    void sendsReceiptForBusinessMessage() {
        Message message = clientMessage(7201L, 77L);
        when(botApiClient.readBusinessMessage("business-1", 7201L, 77L))
                .thenReturn(new TelegramApiResponse(true, null, null, null));

        service.sendReceipt(message.getId());

        verify(botApiClient).readBusinessMessage("business-1", 7201L, 77L);
    }

    @Test
    void skipsWithoutReadPermission() {
        connection.updatePermissions(true, true, false);
        connectionRepository.save(connection);
        Message message = clientMessage(7202L, 78L);

        service.sendReceipt(message.getId());

        verifyNoInteractions(botApiClient);
    }

    @Test
    void skipsWithoutTelegramMessageId() {
        Message message = clientMessage(7203L, null);

        service.sendReceipt(message.getId());

        verifyNoInteractions(botApiClient);
    }

    @Test
    void skipsBotChannel() {
        Client bot = clientService.createClient(7204L, "Bot");
        Message message = messageService.recordClientMessage(bot.getId(), "Hola");
        message.setTelegramMessageId(79L);

        service.sendReceipt(message.getId());

        verifyNoInteractions(botApiClient);
    }

    @Test
    void doesNotFailWhenTelegramFails() {
        Message message = clientMessage(7205L, 80L);
        when(botApiClient.readBusinessMessage("business-1", 7205L, 80L))
                .thenThrow(new IllegalStateException("caído"));

        assertThatCode(() -> service.sendReceipt(message.getId()))
                .doesNotThrowAnyException();
    }
}
