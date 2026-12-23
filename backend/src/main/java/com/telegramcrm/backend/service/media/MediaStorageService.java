package com.telegramcrm.backend.service.media;

import com.telegramcrm.backend.config.MediaProperties;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class MediaStorageService {

    private final MediaProperties properties;

    public MediaStorageService(MediaProperties properties) {
        this.properties = properties;
    }

    public Path createTempFile() throws IOException {
        Path tmp = properties.rootPath().resolve("tmp");
        Files.createDirectories(tmp);
        return Files.createTempFile(tmp, "media-", ".part");
    }

    public String store(Path tempFile, String extension, OffsetDateTime now)
            throws IOException {
        String relative = String.format("%04d/%02d/%02d/%s%s",
                now.getYear(), now.getMonthValue(), now.getDayOfMonth(),
                UUID.randomUUID(), normalizeExtension(extension));
        Path destination = resolve(relative);
        Files.createDirectories(destination.getParent());
        try {
            Files.move(tempFile, destination, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException ex) {
            Files.move(tempFile, destination, StandardCopyOption.REPLACE_EXISTING);
        }
        return relative;
    }

    public Path resolve(String relativePath) {
        Path root = properties.rootPath();
        Path resolved = root.resolve(relativePath).normalize();
        if (!resolved.startsWith(root)) {
            throw new IllegalArgumentException("Ruta de medio no válida");
        }
        return resolved;
    }

    public void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // Limpieza best-effort.
        }
    }

    static String normalizeExtension(String extension) {
        if (extension == null || !extension.matches("\\.[A-Za-z0-9]{1,10}")) {
            return ".bin";
        }
        return extension.toLowerCase(Locale.ROOT);
    }
}
