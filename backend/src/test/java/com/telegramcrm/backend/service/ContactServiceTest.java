package com.telegramcrm.backend.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.telegramcrm.backend.domain.BusinessConnection;
import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.service.business.BusinessConnectionService;
import com.telegramcrm.backend.telegram.TelegramBotApiClient;
import com.telegramcrm.backend.telegram.TelegramContact;
import com.telegramcrm.backend.telegram.TelegramProfile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class ContactServiceTest {

    @Autowired
    private ContactService service;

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
        client = clientService.createClient(7601L, "Ana");
    }

    private TelegramContact contact(long chatId, Long contactUserId, String phone) {
        return new TelegramContact(
                chatId, 7602L, null, contactUserId, phone,
                new TelegramProfile("Ana", null, null));
    }

    @Test
    void storesOwnContactAndNotifiesPanel() {
        service.handle(996001L, contact(7601L, 7602L, "+34 600 123 456"));

        assertThat(clientService.getById(client.getId()).getContactPhone())
                .isEqualTo("+34600123456");
        assertThat(messageService.getConversation(client.getId())).hasSize(1);
    }

    @Test
    void rejectsForeignContact() {
        service.handle(996002L, contact(7601L, 9999L, "+34600123456"));

        assertThat(clientService.getById(client.getId()).getContactPhone()).isNull();
        assertThat(messageService.getConversation(client.getId())).isEmpty();
    }

    @Test
    void ignoresDuplicateContact() {
        service.handle(996003L, contact(7601L, 7602L, "+34600123456"));
        service.handle(996004L, contact(7601L, 7602L, "+34600123456"));

        assertThat(messageService.getConversation(client.getId())).hasSize(1);
    }

    @Test
    void ignoresInvalidPhone() {
        service.handle(996005L, contact(7601L, 7602L, "abc"));

        assertThat(clientService.getById(client.getId()).getContactPhone()).isNull();
        assertThat(messageService.getConversation(client.getId())).isEmpty();
    }

    @Test
    void storesBusinessContactForBusinessClient() {
        BusinessConnection connection = connectionService.upsert(
                "business-1", 555L, "asesor", true, true);
        Client business = clientService.findOrCreateBusinessClient(
                connection, 7603L, "Luis");

        service.handle(996006L, new TelegramContact(
                7603L, 7604L, "business-1", 7604L, "+34600999888",
                new TelegramProfile("Luis", null, null)));

        assertThat(clientService.getById(business.getId()).getContactPhone())
                .isEqualTo("+34600999888");
    }
}
