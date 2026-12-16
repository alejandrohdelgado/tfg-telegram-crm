package com.telegramcrm.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import com.telegramcrm.backend.config.TelegramProperties;
import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.MessageSender;
import com.telegramcrm.backend.repository.MessageRepository;
import com.telegramcrm.backend.telegram.TelegramBotApiClient;
import com.telegramcrm.backend.telegram.TelegramIncomingMessage;
import com.telegramcrm.backend.telegram.TelegramProfile;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class TelegramMessageServiceTest {

    @Autowired
    private TelegramMessageService telegramMessageService;

    @Autowired
    private ClientService clientService;

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private TelegramProperties properties;

    @MockitoBean
    private TelegramBotApiClient botApiClient;

    @Test
    void privateTextCreatesClientMessageAndSendsConfirmation() {
        telegramMessageService.handle(950001L, new TelegramIncomingMessage(
                930001L, "Necesito ayuda", new TelegramProfile("Ana", null, null)));

        Client client = clientService.getByTelegramChatId(930001L);
        var messages = messageRepository.findByClientIdOrderByCreatedAtAscIdAsc(client.getId());

        assertThat(messages).hasSize(1);
        assertThat(messages.getFirst().getSender()).isEqualTo(MessageSender.CLIENT);
        assertThat(messages.getFirst().getContent()).isEqualTo("Necesito ayuda");
        verify(botApiClient).sendMessage(930001L, properties.confirmationMessage());
    }

    @Test
    void startCommandDoesNotCreateMessage() {
        telegramMessageService.handle(950002L, new TelegramIncomingMessage(
                930002L, "/start", new TelegramProfile("Ana", null, null)));

        Client client = clientService.getByTelegramChatId(930002L);

        assertThat(messageRepository.findByClientIdOrderByCreatedAtAscIdAsc(client.getId())).isEmpty();
        verify(botApiClient).sendWelcome(930002L, properties.welcomeMessage());
    }

    @Test
    void blankTextIsNotStoredAndReceivesUnsupportedReply() {
        telegramMessageService.handle(950003L, new TelegramIncomingMessage(
                930003L, "   ", new TelegramProfile("Ana", null, null)));

        Client client = clientService.getByTelegramChatId(930003L);

        assertThat(messageRepository.findByClientIdOrderByCreatedAtAscIdAsc(client.getId())).isEmpty();
        verify(botApiClient).sendMessage(930003L, properties.unsupportedMessage());
    }

    @Test
    void mediaMessageIsNotStoredAndReceivesUnsupportedReply() {
        telegramMessageService.handle(950004L, new TelegramIncomingMessage(
                930004L, null, new TelegramProfile("Ana", null, null)));

        Client client = clientService.getByTelegramChatId(930004L);

        assertThat(messageRepository.findByClientIdOrderByCreatedAtAscIdAsc(client.getId())).isEmpty();
        verify(botApiClient).sendMessage(930004L, properties.unsupportedMessage());
    }

    @Test
    void tooLongTextIsNotStoredAndReceivesUnsupportedReply() {
        telegramMessageService.handle(950005L, new TelegramIncomingMessage(
                930005L, "a".repeat(4097), new TelegramProfile("Ana", null, null)));

        Client client = clientService.getByTelegramChatId(930005L);

        assertThat(messageRepository.findByClientIdOrderByCreatedAtAscIdAsc(client.getId())).isEmpty();
        verify(botApiClient).sendMessage(930005L, properties.unsupportedMessage());
    }
}
