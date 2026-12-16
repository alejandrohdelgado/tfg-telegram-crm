package com.telegramcrm.backend.web.telegram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.repository.MessageRepository;
import com.telegramcrm.backend.service.ClientService;
import com.telegramcrm.backend.telegram.TelegramBotApiClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = "app.telegram.webhook-secret=test-secret")
class TelegramWebhookIntegrationTest {

    private static final String SECRET_HEADER = "X-Telegram-Bot-Api-Secret-Token";
    private static final String BODY = """
            {"update_id":980001,"message":{"chat":{"id":980001,"type":"private"},
             "from":{"first_name":"Ana"},"text":"Hola"}}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ClientService clientService;

    @Autowired
    private MessageRepository messageRepository;

    @MockitoBean
    private TelegramBotApiClient botApiClient;

    @Test
    void privateTextUpdateCreatesClientAndMessageOnce() throws Exception {
        mockMvc.perform(post("/api/v1/telegram/webhook")
                        .header(SECRET_HEADER, "test-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/telegram/webhook")
                        .header(SECRET_HEADER, "test-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isOk());

        Client client = clientService.getByTelegramChatId(980001L);
        assertThat(messageRepository
                .findByClientIdOrderByCreatedAtAscIdAsc(client.getId())).hasSize(1);
        verify(botApiClient, times(1)).sendWelcome(anyLong(), anyString());
        verify(botApiClient, times(1)).sendMessage(anyLong(), anyString());
    }
}
