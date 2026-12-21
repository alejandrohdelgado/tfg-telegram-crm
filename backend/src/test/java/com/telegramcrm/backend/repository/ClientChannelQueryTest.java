package com.telegramcrm.backend.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.telegramcrm.backend.domain.BusinessConnection;
import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.ConversationChannel;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class ClientChannelQueryTest {

    @Autowired
    private ClientRepository clientRepository;

    @Autowired
    private BusinessConnectionRepository businessConnectionRepository;

    @Test
    void separatesBotAndBusinessClientsWithTheSameChatId() {
        Client bot = clientRepository.save(new Client(930001L, "Bot"));
        BusinessConnection connection = businessConnectionRepository.save(
                new BusinessConnection("business-1", 555L, "asesor"));
        Client business = clientRepository.save(new Client(
                930001L, "Business", ConversationChannel.BUSINESS, connection));

        assertThat(clientRepository.findByTelegramChatIdAndChannel(
                930001L, ConversationChannel.BOT)).contains(bot);
        assertThat(clientRepository.findByTelegramChatIdAndBusinessConnectionId(
                930001L, connection.getId())).contains(business);
    }
}
