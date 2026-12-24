package com.telegramcrm.backend.service.business;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import com.telegramcrm.backend.config.TelegramProperties;
import com.telegramcrm.backend.domain.BusinessConnection;
import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.ConversationChannel;
import com.telegramcrm.backend.domain.MessageSender;
import com.telegramcrm.backend.service.ClientService;
import com.telegramcrm.backend.service.MessageService;
import com.telegramcrm.backend.telegram.TelegramBotApiClient;
import com.telegramcrm.backend.telegram.TelegramBusinessContact;
import com.telegramcrm.backend.telegram.TelegramProfile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class BusinessMessageServiceTest {

    @Autowired
    private BusinessMessageService service;

    @Autowired
    private BusinessConnectionService connectionService;

    @Autowired
    private ClientService clientService;

    @Autowired
    private MessageService messageService;

    @Autowired
    private TelegramProperties properties;

    @MockitoBean
    private TelegramBotApiClient botApiClient;

    private BusinessConnection connection;

    @BeforeEach
    void setUp() {
        connection =
                connectionService.upsert("business-1", 555L, "asesor", true, true);
    }

    @Test
    void storesClientBusinessMessage() {
        service.handle(990101L, new TelegramBusinessContact(
                "business-1", 7001L, 7002L, 11L, "Hola",
                new TelegramProfile("Ana", null, null)));

        Client client = clientService
                .findBusinessClient(7001L, connection.getId())
                .orElseThrow();
        var messages = messageService.getConversation(client.getId());

        assertThat(messages).hasSize(1);
        assertThat(messages.getFirst().getSender()).isEqualTo(MessageSender.CLIENT);
        assertThat(messages.getFirst().getTelegramMessageId()).isEqualTo(11L);
    }

    @Test
    void mirrorsMessagesSentByTheBusinessUser() {
        service.handle(990102L, new TelegramBusinessContact(
                "business-1", 7001L, 555L, 12L, "Respuesta",
                new TelegramProfile("Asesor", null, null)));

        Client client = clientService
                .findBusinessClient(7001L, connection.getId())
                .orElseThrow();
        var messages = messageService.getConversation(client.getId());
        assertThat(messages).hasSize(1);
        assertThat(messages.getFirst().getSender()).isEqualTo(MessageSender.ADVISOR);
    }

    @Test
    void keepsBusinessClientSeparateFromBotClient() {
        Client bot = clientService.createClient(7001L, "Bot");

        service.handle(990103L, new TelegramBusinessContact(
                "business-1", 7001L, 7002L, 13L, "Hola",
                new TelegramProfile("Ana", null, null)));

        Client business = clientService
                .findBusinessClient(7001L, connection.getId())
                .orElseThrow();
        assertThat(business.getId()).isNotEqualTo(bot.getId());
        assertThat(business.getChannel()).isEqualTo(ConversationChannel.BUSINESS);
    }

    @Test
    void startCommandSendsBusinessWelcomeWithoutStoringIt() {
        service.handle(990105L, new TelegramBusinessContact(
                "business-1", 7005L, 7002L, 15L, "/start",
                new TelegramProfile("Ana", null, null)));

        verify(botApiClient).sendBusinessWelcome(
                "business-1", 7005L, properties.welcomeMessage());
        Client client = clientService
                .findBusinessClient(7005L, connection.getId())
                .orElseThrow();
        assertThat(messageService.getConversation(client.getId())).isEmpty();
    }

    @Test
    void ignoresBlankText() {
        service.handle(990104L, new TelegramBusinessContact(
                "business-1", 7001L, 7002L, 14L, "   ",
                new TelegramProfile("Ana", null, null)));

        assertThat(clientService.findBusinessClient(7001L, connection.getId()))
                .isEmpty();
    }
}
