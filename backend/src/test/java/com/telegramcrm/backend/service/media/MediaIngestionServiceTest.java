package com.telegramcrm.backend.service.media;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.telegramcrm.backend.domain.BusinessConnection;
import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.MediaKind;
import com.telegramcrm.backend.repository.MediaFileRepository;
import com.telegramcrm.backend.service.ClientService;
import com.telegramcrm.backend.service.MessageService;
import com.telegramcrm.backend.service.business.BusinessConnectionService;
import com.telegramcrm.backend.telegram.TelegramBotApiClient;
import com.telegramcrm.backend.telegram.TelegramFile;
import com.telegramcrm.backend.telegram.TelegramMedia;
import com.telegramcrm.backend.telegram.TelegramProfile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
@TestPropertySource(properties = "app.media.max-download-bytes=8")
class MediaIngestionServiceTest {

    @Autowired
    private MediaIngestionService service;

    @Autowired
    private ClientService clientService;

    @Autowired
    private MessageService messageService;

    @Autowired
    private MediaFileRepository mediaFileRepository;

    @Autowired
    private BusinessConnectionService connectionService;

    @MockitoBean
    private TelegramBotApiClient botApiClient;

    @MockitoBean
    private MediaStorageService storage;

    @TempDir
    Path tempDir;

    private Client client;

    @BeforeEach
    void setUp() throws IOException {
        client = clientService.createClient(7701L, "Ana");
        when(storage.createTempFile())
                .thenAnswer(invocation -> Files.createTempFile(tempDir, "media", ".part"));
        when(storage.store(any(Path.class), anyString(), any(OffsetDateTime.class)))
                .thenReturn("2026/12/23/uuid.pdf");
    }

    private TelegramMedia document(String uniqueId, Long size) {
        return new TelegramMedia(
                "file-1", uniqueId, size, "factura.pdf",
                "application/pdf", MediaKind.DOCUMENT, null);
    }

    private TelegramProfile profile() {
        return new TelegramProfile("Ana", null, null);
    }

    private void stubDownload(byte[] content) {
        when(botApiClient.getFile("file-1")).thenReturn(new TelegramFile(
                "file-1", "telegram-unique", (long) content.length, "media/file.pdf"));
        when(botApiClient.downloadFile("media/file.pdf"))
                .thenReturn(new ByteArrayResource(content));
    }

    @Test
    void storesDocument() {
        stubDownload("hola".getBytes());

        service.handle(997001L, 7701L, null, 7702L, profile(), document("u1", 4L));

        assertThat(messageService.getConversation(client.getId())).hasSize(1);
        assertThat(mediaFileRepository.findByClientIdAndFileUniqueId(
                client.getId(), "u1")).isPresent();
        verify(botApiClient).sendMessage(7701L, "Archivo recibido");
    }

    @Test
    void rejectsDeclaredOversize() {
        service.handle(997002L, 7701L, null, 7702L, profile(), document("u2", 9L));

        verify(botApiClient, never()).getFile(anyString());
        verify(botApiClient).sendMessage(7701L, "El archivo es demasiado grande");
    }

    @Test
    void rejectsRealOversizeAndDeletesTemp() {
        when(botApiClient.getFile("file-1")).thenReturn(
                new TelegramFile("file-1", "telegram-unique", 4L, "media/file.pdf"));
        when(botApiClient.downloadFile("media/file.pdf"))
                .thenReturn(new ByteArrayResource(new byte[20]));

        service.handle(997003L, 7701L, null, 7702L, profile(), document("u3", 4L));

        verify(storage).deleteQuietly(any(Path.class));
        assertThat(messageService.getConversation(client.getId())).isEmpty();
    }

    @Test
    void deduplicatesByUniqueId() {
        stubDownload("hola".getBytes());

        service.handle(997004L, 7701L, null, 7702L, profile(), document("u4", 4L));
        service.handle(997005L, 7701L, null, 7702L, profile(), document("u4", 4L));

        assertThat(messageService.getConversation(client.getId())).hasSize(1);
    }

    @Test
    void rejectsUnsupportedMime() {
        TelegramMedia media = new TelegramMedia(
                "file-1", "u5", 4L, "x.exe",
                "application/x-msdownload", MediaKind.DOCUMENT, null);

        service.handle(997006L, 7701L, null, 7702L, profile(), media);

        verify(botApiClient, never()).getFile(anyString());
        verify(botApiClient).sendMessage(7701L, "El tipo de archivo no está permitido");
    }

    @Test
    void ignoresMediaFromTheBusinessUser() {
        BusinessConnection connection = connectionService.upsert(
                "business-1", 555L, "asesor", true, true);

        service.handle(997007L, 7701L, "business-1", 555L, profile(),
                document("u6", 4L));

        assertThat(clientService.findBusinessClient(7701L, connection.getId()))
                .isEmpty();
        verifyNoInteractions(botApiClient);
    }

    @Test
    void sanitizesFileName() {
        assertThat(MediaIngestionService.safeFileName("../../etc/passwd"))
                .isEqualTo("passwd");
    }
}
