package com.telegramcrm.backend.web.telegram;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.telegramcrm.backend.config.TelegramProperties;
import com.telegramcrm.backend.service.CallbackService;
import com.telegramcrm.backend.service.ContactService;
import com.telegramcrm.backend.service.media.MediaIngestionService;
import com.telegramcrm.backend.service.TelegramMessageService;
import com.telegramcrm.backend.service.TelegramUpdateService;
import com.telegramcrm.backend.service.business.BusinessConnectionService;
import com.telegramcrm.backend.service.business.BusinessDeletionService;
import com.telegramcrm.backend.service.business.BusinessMessageService;
import com.telegramcrm.backend.telegram.TelegramBusinessContact;
import com.telegramcrm.backend.telegram.TelegramCallback;
import com.telegramcrm.backend.telegram.TelegramContact;
import com.telegramcrm.backend.domain.MediaKind;
import com.telegramcrm.backend.telegram.TelegramDeletedMessages;
import com.telegramcrm.backend.telegram.TelegramMedia;
import com.telegramcrm.backend.telegram.TelegramIncomingMessage;
import com.telegramcrm.backend.telegram.TelegramProfile;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(TelegramWebhookController.class)
@EnableConfigurationProperties(TelegramProperties.class)
@TestPropertySource(properties = "app.telegram.webhook-secret=test-secret")
class TelegramWebhookControllerTest {

    private static final String SECRET_HEADER = "X-Telegram-Bot-Api-Secret-Token";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TelegramUpdateService updateService;

    @MockitoBean
    private TelegramMessageService messageService;

    @MockitoBean
    private BusinessConnectionService businessConnectionService;

    @MockitoBean
    private BusinessMessageService businessMessageService;

    @MockitoBean
    private BusinessDeletionService businessDeletionService;

    @MockitoBean
    private CallbackService callbackService;

    @MockitoBean
    private ContactService contactService;

    @MockitoBean
    private MediaIngestionService mediaIngestionService;

    @Test
    void rejectsMissingSecret() throws Exception {
        mockMvc.perform(post("/api/v1/telegram/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"update_id\":1}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(updateService);
    }

    @Test
    void rejectsWrongSecret() throws Exception {
        mockMvc.perform(post("/api/v1/telegram/webhook")
                        .header(SECRET_HEADER, "wrong")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"update_id\":1}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(updateService);
    }

    @Test
    void duplicateUpdateReturnsOkWithoutReprocessing() throws Exception {
        when(updateService.claim(10L)).thenReturn(false);

        mockMvc.perform(post("/api/v1/telegram/webhook")
                        .header(SECRET_HEADER, "test-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"update_id":10,"message":{"chat":{"id":7,"type":"private"},"text":"Hola"}}
                                """))
                .andExpect(status().isOk());
        verify(updateService, never()).markProcessed(anyLong(), anyString());
    }

    @Test
    void ignoresUpdatesFromNonPrivateChats() throws Exception {
        when(updateService.claim(11L)).thenReturn(true);

        mockMvc.perform(post("/api/v1/telegram/webhook")
                        .header(SECRET_HEADER, "test-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"update_id":11,"message":{"chat":{"id":7,"type":"group"},"text":"Hola"}}
                                """))
                .andExpect(status().isOk());
        verify(updateService).markProcessed(11L, "IGNORED");
    }

    @Test
    void acceptsPrivateTextUpdate() throws Exception {
        when(updateService.claim(12L)).thenReturn(true);

        mockMvc.perform(post("/api/v1/telegram/webhook")
                        .header(SECRET_HEADER, "test-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"update_id":12,"message":{"chat":{"id":7,"type":"private"},
                                 "from":{"first_name":"Ana","last_name":"López","username":"ana"},
                                 "text":"Hola"}}
                                """))
                .andExpect(status().isOk());
        verify(messageService).handle(12L, new TelegramIncomingMessage(
                7L, "Hola", new TelegramProfile("Ana", "López", "ana")));
    }

    @Test
    void routesBusinessConnectionUpdate() throws Exception {
        when(updateService.claim(20L)).thenReturn(true);

        mockMvc.perform(post("/api/v1/telegram/webhook")
                        .header(SECRET_HEADER, "test-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"update_id":20,"business_connection":
                                 {"id":"b1","user":{"id":555,"username":"asesor"},
                                  "is_enabled":true,"can_reply":true}}
                                """))
                .andExpect(status().isOk());

        verify(businessConnectionService).upsert("b1", 555L, "asesor", true, true);
        verify(updateService).markProcessed(20L, "BUSINESS_CONNECTION");
    }

    @Test
    void routesBusinessMessageUpdate() throws Exception {
        when(updateService.claim(21L)).thenReturn(true);

        mockMvc.perform(post("/api/v1/telegram/webhook")
                        .header(SECRET_HEADER, "test-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"update_id":21,"business_message":
                                 {"message_id":31,"business_connection_id":"b1",
                                  "chat":{"id":7001,"type":"private"},
                                  "from":{"id":7002,"first_name":"Ana","username":"ana"},
                                  "text":"Hola"}}
                                """))
                .andExpect(status().isOk());

        verify(businessMessageService).handle(21L, new TelegramBusinessContact(
                "b1", 7001L, 7002L, 31L, "Hola",
                new TelegramProfile("Ana", null, "ana")));
    }

    @Test
    void routesDeletedBusinessMessagesUpdate() throws Exception {
        when(updateService.claim(22L)).thenReturn(true);

        mockMvc.perform(post("/api/v1/telegram/webhook")
                        .header(SECRET_HEADER, "test-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"update_id":22,"deleted_business_messages":
                                 {"business_connection_id":"b1",
                                  "chat":{"id":7001,"type":"private"},
                                  "message_ids":[31,32]}}
                                """))
                .andExpect(status().isOk());

        verify(businessDeletionService).markDeleted(
                new TelegramDeletedMessages("b1", 7001L, java.util.List.of(31L, 32L)));
        verify(updateService).markProcessed(22L, "DELETED");
    }

    @Test
    void routesCallbackQueryUpdate() throws Exception {
        when(updateService.claim(23L)).thenReturn(true);

        mockMvc.perform(post("/api/v1/telegram/webhook")
                        .header(SECRET_HEADER, "test-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"update_id":23,"callback_query":
                                 {"id":"cb-1","from":{"id":7002,"first_name":"Ana"},
                                  "message":{"message_id":5,
                                   "chat":{"id":7001,"type":"private"}},
                                  "data":"menu:consulta"}}
                                """))
                .andExpect(status().isOk());

        verify(callbackService).handle(23L, new TelegramCallback(
                "cb-1", 7001L, 7002L, null, "menu:consulta",
                new TelegramProfile("Ana", null, null)));
    }

    @Test
    void routesContactUpdate() throws Exception {
        when(updateService.claim(24L)).thenReturn(true);

        mockMvc.perform(post("/api/v1/telegram/webhook")
                        .header(SECRET_HEADER, "test-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"update_id":24,"message":
                                 {"chat":{"id":7001,"type":"private"},
                                  "from":{"id":7002,"first_name":"Ana"},
                                  "contact":{"phone_number":"+34600123456",
                                   "user_id":7002,"first_name":"Ana"}}}
                                """))
                .andExpect(status().isOk());

        verify(contactService).handle(24L, new TelegramContact(
                7001L, 7002L, null, 7002L, "+34600123456",
                new TelegramProfile("Ana", null, null)));
    }

    @Test
    void routesDocumentUpdate() throws Exception {
        when(updateService.claim(25L)).thenReturn(true);

        mockMvc.perform(post("/api/v1/telegram/webhook")
                        .header(SECRET_HEADER, "test-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"update_id":25,"message":
                                 {"chat":{"id":7001,"type":"private"},
                                  "from":{"id":7002,"first_name":"Ana"},
                                  "document":{"file_id":"f1","file_unique_id":"u1",
                                   "file_name":"a.pdf","mime_type":"application/pdf",
                                   "file_size":10}}}
                                """))
                .andExpect(status().isOk());

        verify(mediaIngestionService).handle(
                25L, 7001L, null, 7002L,
                new TelegramProfile("Ana", null, null),
                new TelegramMedia("f1", "u1", 10L, "a.pdf",
                        "application/pdf", MediaKind.DOCUMENT, null));
    }

    @Test
    void rejectsUpdateWithoutUpdateId() throws Exception {
        mockMvc.perform(post("/api/v1/telegram/webhook")
                        .header(SECRET_HEADER, "test-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        verifyNoInteractions(updateService);
    }
}
