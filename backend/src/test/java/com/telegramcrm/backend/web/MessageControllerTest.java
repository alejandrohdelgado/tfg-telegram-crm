package com.telegramcrm.backend.web;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.domain.MessageDeliveryStatus;
import com.telegramcrm.backend.domain.MessageSender;
import com.telegramcrm.backend.exception.ResourceNotFoundException;
import com.telegramcrm.backend.service.MessageService;
import com.telegramcrm.backend.service.TelegramSendService;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(MessageController.class)
class MessageControllerTest {

    private static final UUID CLIENT_ID =
            UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID MESSAGE_ID =
            UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final OffsetDateTime CREATED_AT =
            OffsetDateTime.of(2026, 12, 1, 10, 15, 0, 0, ZoneOffset.UTC);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MessageService messageService;

    @MockitoBean
    private TelegramSendService telegramSendService;

    @Test
    void listsConversationWithContractFields() throws Exception {
        when(messageService.getConversation(CLIENT_ID))
                .thenReturn(List.of(message(MessageSender.CLIENT, MessageDeliveryStatus.DELIVERED)));

        mockMvc.perform(get("/api/v1/clients/{clientId}/messages", CLIENT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(MESSAGE_ID.toString()))
                .andExpect(jsonPath("$[0].clientId").value(CLIENT_ID.toString()))
                .andExpect(jsonPath("$[0].sender").value("CLIENT"))
                .andExpect(jsonPath("$[0].content").value("Hola, tengo una duda"))
                .andExpect(jsonPath("$[0].deliveryStatus").value("DELIVERED"))
                .andExpect(jsonPath("$[0].readByAdvisor").value(false))
                .andExpect(jsonPath("$[0].readByClient").value(false))
                .andExpect(jsonPath("$[0].createdAt").value("2026-12-01T10:15:00Z"));
    }

    @Test
    void returnsEmptyListForClientWithoutMessages() throws Exception {
        when(messageService.getConversation(CLIENT_ID)).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/clients/{clientId}/messages", CLIENT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void returns404WhenClientDoesNotExist() throws Exception {
        when(messageService.getConversation(CLIENT_ID))
                .thenThrow(new ResourceNotFoundException("No existe un cliente con id " + CLIENT_ID));

        mockMvc.perform(get("/api/v1/clients/{clientId}/messages", CLIENT_ID))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail")
                        .value("No existe un cliente con id " + CLIENT_ID));
    }

    @Test
    void returns400WhenClientIdIsNotAnUuid() throws Exception {
        mockMvc.perform(get("/api/v1/clients/not-a-uuid/messages"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail")
                        .value("El parámetro 'clientId' tiene un formato inválido"));
    }

    @Test
    void createsAdvisorMessageAndReturns201WithLocation() throws Exception {
        when(messageService.recordAdvisorMessage(CLIENT_ID, "  Hola  "))
                .thenReturn(message(MessageSender.ADVISOR, MessageDeliveryStatus.PENDING, "Hola"));

        mockMvc.perform(post("/api/v1/clients/{clientId}/messages", CLIENT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"  Hola  \"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location",
                        "/api/v1/clients/" + CLIENT_ID + "/messages"))
                .andExpect(jsonPath("$.id").value(MESSAGE_ID.toString()))
                .andExpect(jsonPath("$.clientId").value(CLIENT_ID.toString()))
                .andExpect(jsonPath("$.sender").value("ADVISOR"))
                .andExpect(jsonPath("$.content").value("Hola"))
                .andExpect(jsonPath("$.deliveryStatus").value("PENDING"));
    }

    @Test
    void rejectsBlankContentWithoutCallingTheService() throws Exception {
        mockMvc.perform(post("/api/v1/clients/{clientId}/messages", CLIENT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.content").value("El contenido es obligatorio"));

        verifyNoInteractions(messageService);
    }

    @Test
    void rejectsContentLongerThan4096Characters() throws Exception {
        String tooLong = "a".repeat(4097);

        mockMvc.perform(post("/api/v1/clients/{clientId}/messages", CLIENT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"" + tooLong + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.content")
                        .value("El contenido no puede superar los 4096 caracteres"));

        verify(messageService, never()).recordAdvisorMessage(any(), any());
    }

    @Test
    void returns404WhenSendingToUnknownClient() throws Exception {
        when(messageService.recordAdvisorMessage(CLIENT_ID, "Hola"))
                .thenThrow(new ResourceNotFoundException("No existe un cliente con id " + CLIENT_ID));

        mockMvc.perform(post("/api/v1/clients/{clientId}/messages", CLIENT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Hola\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("No existe un cliente con id " + CLIENT_ID));
    }

    @Test
    void marksClientMessageAsRead() throws Exception {
        Message read = message(MessageSender.CLIENT, MessageDeliveryStatus.READ, "Hola");
        read.setReadByAdvisor(true);
        read.setReadAt(CREATED_AT.plusMinutes(1));
        when(messageService.markReadByAdvisor(MESSAGE_ID)).thenReturn(read);

        mockMvc.perform(patch("/api/v1/messages/{messageId}/read", MESSAGE_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(MESSAGE_ID.toString()))
                .andExpect(jsonPath("$.readByAdvisor").value(true))
                .andExpect(jsonPath("$.deliveryStatus").value("READ"))
                .andExpect(jsonPath("$.readAt").value("2026-12-01T10:16:00Z"));
    }

    @Test
    void returns409WhenMessageBelongsToTheAdvisor() throws Exception {
        when(messageService.markReadByAdvisor(MESSAGE_ID))
                .thenThrow(new IllegalStateException(
                        "Un mensaje del asesor no puede marcarse como leído por el asesor"));

        mockMvc.perform(patch("/api/v1/messages/{messageId}/read", MESSAGE_ID))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail")
                        .value("Un mensaje del asesor no puede marcarse como leído por el asesor"));
    }

    @Test
    void returns404WhenMessageDoesNotExist() throws Exception {
        when(messageService.markReadByAdvisor(MESSAGE_ID))
                .thenThrow(new ResourceNotFoundException("No existe un mensaje con id " + MESSAGE_ID));

        mockMvc.perform(patch("/api/v1/messages/{messageId}/read", MESSAGE_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("No existe un mensaje con id " + MESSAGE_ID));
    }

    @Test
    void returns400WhenMessageIdIsNotAnUuid() throws Exception {
        mockMvc.perform(patch("/api/v1/messages/not-a-uuid/read"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail")
                        .value("El parámetro 'messageId' tiene un formato inválido"));
    }

    @Test
    void retriesFailedMessage() throws Exception {
        when(telegramSendService.retryManually(MESSAGE_ID))
                .thenReturn(message(MessageSender.ADVISOR, MessageDeliveryStatus.PENDING));

        mockMvc.perform(post("/api/v1/messages/{messageId}/retry", MESSAGE_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deliveryStatus").value("PENDING"));

        verify(telegramSendService).retryManually(MESSAGE_ID);
    }

    private Message message(MessageSender sender, MessageDeliveryStatus status) {
        return message(sender, status, "Hola, tengo una duda");
    }

    private Message message(MessageSender sender, MessageDeliveryStatus status, String content) {
        Client client = new Client(123456789L, "Asesoría Canarias");
        ReflectionTestUtils.setField(client, "id", CLIENT_ID);
        Message message = new Message(client, sender, content);
        ReflectionTestUtils.setField(message, "id", MESSAGE_ID);
        ReflectionTestUtils.setField(message, "createdAt", CREATED_AT);
        message.setDeliveryStatus(status);
        return message;
    }
}
