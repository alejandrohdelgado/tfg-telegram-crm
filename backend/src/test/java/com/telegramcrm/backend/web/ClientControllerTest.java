package com.telegramcrm.backend.web;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.telegramcrm.backend.domain.ConversationChannel;
import com.telegramcrm.backend.service.ClientService;
import com.telegramcrm.backend.service.ClientSummary;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ClientController.class)
class ClientControllerTest {

    private static final UUID FIRST_ID =
            UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID SECOND_ID =
            UUID.fromString("22222222-2222-2222-2222-222222222222");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ClientService clientService;

    @Test
    void listsClientSummariesWithContractFields() throws Exception {
        when(clientService.listSummaries()).thenReturn(List.of(
                new ClientSummary(FIRST_ID, "Asesoría Canarias", 123456789L, 3,
                        OffsetDateTime.of(2026, 12, 1, 10, 15, 0, 0, ZoneOffset.UTC),
                        ConversationChannel.BOT, true, null, null),
                new ClientSummary(SECOND_ID, "Sin mensajes", 987654321L, 0, null,
                        ConversationChannel.BOT, true, null, null)));

        mockMvc.perform(get("/api/v1/clients"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(FIRST_ID.toString()))
                .andExpect(jsonPath("$[0].name").value("Asesoría Canarias"))
                .andExpect(jsonPath("$[0].telegramChatId").value(123456789))
                .andExpect(jsonPath("$[0].unreadCount").value(3))
                .andExpect(jsonPath("$[0].lastMessageAt").value("2026-12-01T10:15:00Z"))
                .andExpect(jsonPath("$[1].unreadCount").value(0))
                .andExpect(jsonPath("$[1].lastMessageAt").value(nullValue()))
                .andExpect(jsonPath("$[0].createdAt").doesNotExist())
                .andExpect(jsonPath("$[0].messages").doesNotExist());
    }

    @Test
    void returnsEmptyListWhenThereAreNoClients() throws Exception {
        when(clientService.listSummaries()).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/clients"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }
}
