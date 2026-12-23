package com.telegramcrm.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.telegramcrm.backend.domain.BusinessConnection;
import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.MenuAction;
import com.telegramcrm.backend.service.business.BusinessConnectionService;
import com.telegramcrm.backend.telegram.TelegramBotApiClient;
import com.telegramcrm.backend.telegram.TelegramCallback;
import com.telegramcrm.backend.telegram.TelegramProfile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class CallbackServiceTest {

    @Autowired
    private CallbackService service;

    @Autowired
    private ClientService clientService;

    @Autowired
    private MessageService messageService;

    @Autowired
    private BusinessConnectionService connectionService;

    @MockitoBean
    private TelegramBotApiClient botApiClient;

    private Client client;

    @BeforeEach
    void setUp() {
        client = clientService.createClient(7401L, "Ana");
    }

    @Test
    void answersMenuCallbackAndStoresLabel() {
        service.handle(995001L, new TelegramCallback(
                "cb-1", 7401L, 7402L, null, "menu:consulta",
                new TelegramProfile("Ana", null, null)));

        verify(botApiClient).answerCallbackQuery(
                "cb-1", MenuAction.CONSULTA.response());
        verify(botApiClient).sendMessage(
                7401L, MenuAction.CONSULTA.response());
        assertThat(messageService.getConversation(client.getId()))
                .singleElement()
                .extracting(message -> message.getContent())
                .isEqualTo("Tengo una consulta");
    }

    @Test
    void unknownCallbackRespondsGenericWithoutStoring() {
        service.handle(995002L, new TelegramCallback(
                "cb-2", 7401L, 7402L, null, "menu:otro",
                new TelegramProfile("Ana", null, null)));

        verify(botApiClient).answerCallbackQuery(
                "cb-2", "Opción no disponible. Escribe tu consulta y te ayudamos.");
        assertThat(messageService.getConversation(client.getId()))
                .singleElement()
                .extracting(message -> message.getContent())
                .isEqualTo("Opción no disponible");
    }

    @Test
    void answerFailureDoesNotPreventConfirmationOrStorage() {
        when(botApiClient.answerCallbackQuery(anyString(), anyString()))
                .thenThrow(new IllegalStateException("caído"));

        service.handle(995003L, new TelegramCallback(
                "cb-3", 7401L, 7402L, null, "menu:asesor",
                new TelegramProfile("Ana", null, null)));

        verify(botApiClient).sendMessage(
                7401L, MenuAction.ASESOR.response());
        assertThat(messageService.getConversation(client.getId())).hasSize(1);
    }

    @Test
    void storesBusinessCallbackForBusinessClient() {
        BusinessConnection connection = connectionService.upsert(
                "business-1", 555L, "asesor", true, true);
        Client business = clientService.findOrCreateBusinessClient(
                connection, 7402L, "Luis");

        service.handle(995004L, new TelegramCallback(
                "cb-4", 7402L, 7403L, "business-1", "menu:asesor",
                new TelegramProfile("Luis", null, null)));

        assertThat(messageService.getConversation(business.getId())).hasSize(1);
    }
}
