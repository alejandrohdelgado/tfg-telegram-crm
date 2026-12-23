package com.telegramcrm.backend.web.media;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.telegramcrm.backend.exception.ResourceNotFoundException;
import com.telegramcrm.backend.service.media.MediaContentService;
import com.telegramcrm.backend.service.media.MediaContentService.MediaContent;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(MediaController.class)
class MediaControllerTest {

    private static final UUID MEDIA_ID =
            UUID.fromString("44444444-4444-4444-4444-444444444444");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MediaContentService mediaContentService;

    @TempDir
    Path tempDir;

    @Test
    void servesImageInline() throws Exception {
        Path file = Files.write(tempDir.resolve("foto.png"), "abc".getBytes());
        when(mediaContentService.load(MEDIA_ID)).thenReturn(
                new MediaContent("foto.png", "image/png", 3L, file));

        mockMvc.perform(get("/api/v1/media/{mediaId}", MEDIA_ID))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(header().string(
                        HttpHeaders.CONTENT_DISPOSITION, containsString("inline")))
                .andExpect(content().bytes("abc".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void servesDocumentAsAttachment() throws Exception {
        Path file = Files.write(tempDir.resolve("factura.pdf"), "pdf".getBytes());
        when(mediaContentService.load(MEDIA_ID)).thenReturn(
                new MediaContent("factura.pdf", "application/pdf", 3L, file));

        mockMvc.perform(get("/api/v1/media/{mediaId}", MEDIA_ID))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        HttpHeaders.CONTENT_DISPOSITION, containsString("attachment")));
    }

    @Test
    void returns404ForUnknownMedia() throws Exception {
        when(mediaContentService.load(MEDIA_ID))
                .thenThrow(new ResourceNotFoundException("No existe un medio"));

        mockMvc.perform(get("/api/v1/media/{mediaId}", MEDIA_ID))
                .andExpect(status().isNotFound());
    }
}
