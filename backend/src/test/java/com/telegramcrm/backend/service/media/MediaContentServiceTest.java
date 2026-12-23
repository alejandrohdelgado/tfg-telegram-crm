package com.telegramcrm.backend.service.media;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.MediaFile;
import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.domain.MessageSender;
import com.telegramcrm.backend.exception.ResourceNotFoundException;
import com.telegramcrm.backend.repository.MediaFileRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;

class MediaContentServiceTest {

    @TempDir
    Path tempDir;

    private final UUID mediaId = UUID.randomUUID();
    private MediaFileRepository repository;
    private MediaStorageService storage;
    private MediaContentService service;

    @BeforeEach
    void setUp() {
        repository = mock(MediaFileRepository.class);
        storage = mock(MediaStorageService.class);
        service = new MediaContentService(repository, storage);
    }

    private MediaFile media() {
        Client client = new Client(42L, "Ana");
        Message message = new Message(client, MessageSender.CLIENT, "Hola");
        MediaFile media = new MediaFile(
                message, client, "factura.pdf", "application/pdf", 3L, "ruta/x.pdf");
        ReflectionTestUtils.setField(media, "id", mediaId);
        return media;
    }

    @Test
    void loadsRegisteredMedia() throws IOException {
        Path file = Files.writeString(tempDir.resolve("x.pdf"), "abc");
        when(repository.findById(mediaId)).thenReturn(Optional.of(media()));
        when(storage.resolve("ruta/x.pdf")).thenReturn(file);

        MediaContentService.MediaContent content = service.load(mediaId);

        assertThat(content.fileName()).isEqualTo("factura.pdf");
        assertThat(content.mimeType()).isEqualTo("application/pdf");
        assertThat(content.path()).isEqualTo(file);
    }

    @Test
    void rejectsUnknownMedia() {
        when(repository.findById(mediaId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.load(mediaId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void rejectsMissingFile() {
        when(repository.findById(mediaId)).thenReturn(Optional.of(media()));
        when(storage.resolve("ruta/x.pdf"))
                .thenReturn(tempDir.resolve("no-existe.pdf"));

        assertThatThrownBy(() -> service.load(mediaId))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
