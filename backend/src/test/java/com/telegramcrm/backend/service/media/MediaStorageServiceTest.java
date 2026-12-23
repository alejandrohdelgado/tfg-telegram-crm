package com.telegramcrm.backend.service.media;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.telegramcrm.backend.config.MediaProperties;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MediaStorageServiceTest {

    @TempDir
    Path tempDir;

    private MediaStorageService service;

    @BeforeEach
    void setUp() {
        service = new MediaStorageService(new MediaProperties(
                tempDir.toString(), 10, 20, List.of("image/png")));
    }

    @Test
    void storesFileUnderDatePath() throws IOException {
        Path temp = Files.createTempFile(tempDir, "in", ".part");
        Files.writeString(temp, "hola");

        String relative = service.store(
                temp, ".txt", OffsetDateTime.parse("2026-12-23T10:00:00Z"));

        assertThat(relative).startsWith("2026/12/23/").endsWith(".txt");
        assertThat(service.resolve(relative)).hasContent("hola");
        assertThat(Files.exists(temp)).isFalse();
    }

    @Test
    void rejectsPathOutsideRoot() {
        assertThatThrownBy(() -> service.resolve("../secreto.txt"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void normalizesUnsafeExtension() {
        assertThat(MediaStorageService.normalizeExtension("../x")).isEqualTo(".bin");
        assertThat(MediaStorageService.normalizeExtension(".PDF")).isEqualTo(".pdf");
    }

    @Test
    void deletesQuietly() throws IOException {
        Path file = Files.writeString(tempDir.resolve("a.txt"), "x");

        service.deleteQuietly(file);

        assertThat(Files.exists(file)).isFalse();
    }
}
