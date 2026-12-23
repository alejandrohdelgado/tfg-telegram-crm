package com.telegramcrm.backend.web.media;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.MediaFile;
import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.domain.MessageSender;
import com.telegramcrm.backend.exception.MediaTooLargeException;
import com.telegramcrm.backend.exception.MediaTypeNotAllowedException;
import com.telegramcrm.backend.exception.ResourceNotFoundException;
import com.telegramcrm.backend.service.media.MediaSendService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(MediaUploadController.class)
class MediaUploadControllerTest {

    private static final UUID CLIENT_ID =
            UUID.fromString("66666666-6666-6666-6666-666666666666");
    private static final UUID MESSAGE_ID =
            UUID.fromString("77777777-7777-7777-7777-777777777777");
    private static final UUID MEDIA_ID =
            UUID.fromString("88888888-8888-8888-8888-888888888888");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MediaSendService mediaSendService;

    private MockMultipartFile file() {
        return new MockMultipartFile(
                "file", "a.pdf", "application/pdf", "x".getBytes());
    }

    private Message message() {
        Client client = new Client(42L, "Ana");
        ReflectionTestUtils.setField(client, "id", CLIENT_ID);
        Message message = new Message(client, MessageSender.ADVISOR, "Factura");
        ReflectionTestUtils.setField(message, "id", MESSAGE_ID);
        MediaFile media = new MediaFile(
                message, client, "a.pdf", "application/pdf", 1L, "ruta/a.pdf");
        ReflectionTestUtils.setField(media, "id", MEDIA_ID);
        message.setMedia(media);
        return message;
    }

    @Test
    void uploadsMedia() throws Exception {
        when(mediaSendService.send(eq(CLIENT_ID), any(), eq("Hola")))
                .thenReturn(message());

        mockMvc.perform(multipart("/api/v1/clients/{clientId}/media", CLIENT_ID)
                        .file(file())
                        .param("caption", "Hola"))
                .andExpect(status().isCreated())
                .andExpect(header().string(
                        "Location", "/api/v1/clients/" + CLIENT_ID + "/messages"))
                .andExpect(jsonPath("$.media.fileName").value("a.pdf"))
                .andExpect(jsonPath("$.media.url")
                        .value("/api/v1/media/" + MEDIA_ID));
    }

    @Test
    void rejectsTooLargeFile() throws Exception {
        when(mediaSendService.send(any(), any(), any()))
                .thenThrow(new MediaTooLargeException());

        mockMvc.perform(multipart("/api/v1/clients/{clientId}/media", CLIENT_ID)
                        .file(file()))
                .andExpect(status().isPayloadTooLarge());
    }

    @Test
    void rejectsUnsupportedType() throws Exception {
        when(mediaSendService.send(any(), any(), any()))
                .thenThrow(new MediaTypeNotAllowedException());

        mockMvc.perform(multipart("/api/v1/clients/{clientId}/media", CLIENT_ID)
                        .file(file()))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void returns404ForUnknownClient() throws Exception {
        when(mediaSendService.send(any(), any(), any()))
                .thenThrow(new ResourceNotFoundException("No existe el cliente"));

        mockMvc.perform(multipart("/api/v1/clients/{clientId}/media", CLIENT_ID)
                        .file(file()))
                .andExpect(status().isNotFound());
    }

    @Test
    void returns400WithoutFile() throws Exception {
        mockMvc.perform(multipart("/api/v1/clients/{clientId}/media", CLIENT_ID)
                        .param("caption", "Hola"))
                .andExpect(status().isBadRequest());
    }
}
