package com.telegramcrm.backend.service.media;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.exception.BusinessReplyNotAllowedException;
import com.telegramcrm.backend.exception.MediaTooLargeException;
import com.telegramcrm.backend.exception.MediaTypeNotAllowedException;
import com.telegramcrm.backend.repository.MediaFileRepository;
import com.telegramcrm.backend.service.ClientService;
import com.telegramcrm.backend.service.MessageService;
import com.telegramcrm.backend.service.business.BusinessConnectionService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
@TestPropertySource(properties = "app.media.max-upload-bytes=4")
class MediaSendServiceTest {

    @Autowired
    private MediaSendService service;

    @Autowired
    private ClientService clientService;

    @Autowired
    private MessageService messageService;

    @Autowired
    private MediaFileRepository mediaFileRepository;

    @Autowired
    private BusinessConnectionService connectionService;

    @MockitoBean
    private MediaStorageService storage;

    @TempDir
    Path tempDir;

    private Client client;

    @BeforeEach
    void setUp() throws IOException {
        client = clientService.createClient(7801L, "Ana");
        when(storage.createTempFile())
                .thenAnswer(invocation -> Files.createTempFile(tempDir, "media", ".part"));
        when(storage.store(any(Path.class), anyString(), any(OffsetDateTime.class)))
                .thenReturn("2026/12/23/uuid.pdf");
    }

    private MockMultipartFile pdf(byte[] content) {
        return new MockMultipartFile(
                "file", "factura.pdf", "application/pdf", content);
    }

    @Test
    void storesUploadedMediaAndMessage() {
        Message message = service.send(client.getId(), pdf("pdf".getBytes()), "Factura");

        assertThat(message.getMedia()).isNotNull();
        assertThat(mediaFileRepository.findByMessageId(message.getId())).isPresent();
        assertThat(messageService.getConversation(client.getId())).hasSize(1);
    }

    @Test
    void rejectsTooLargeFile() {
        assertThatThrownBy(() ->
                service.send(client.getId(), pdf("demasiado".getBytes()), null))
                .isInstanceOf(MediaTooLargeException.class);
        assertThat(messageService.getConversation(client.getId())).isEmpty();
    }

    @Test
    void rejectsUnsupportedMime() {
        MockMultipartFile exe = new MockMultipartFile(
                "file", "x.exe", "application/x-msdownload", "abc".getBytes());

        assertThatThrownBy(() -> service.send(client.getId(), exe, null))
                .isInstanceOf(MediaTypeNotAllowedException.class);
    }

    @Test
    void rejectsEmptyFile() {
        MockMultipartFile empty = new MockMultipartFile(
                "file", "vacio.pdf", "application/pdf", new byte[0]);

        assertThatThrownBy(() -> service.send(client.getId(), empty, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsBusinessUploadWithoutWindow() {
        var connection = connectionService.upsert(
                "business-1", 555L, "asesor", true, true);
        Client business = clientService.findOrCreateBusinessClient(
                connection, 7802L, "Luis");

        assertThatThrownBy(() ->
                service.send(business.getId(), pdf("pdf".getBytes()), null))
                .isInstanceOf(BusinessReplyNotAllowedException.class);
        assertThat(messageService.getConversation(business.getId())).isEmpty();
    }
}
