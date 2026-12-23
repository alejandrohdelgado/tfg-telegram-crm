package com.telegramcrm.backend.service.media;

import com.telegramcrm.backend.domain.MediaFile;
import com.telegramcrm.backend.exception.ResourceNotFoundException;
import com.telegramcrm.backend.repository.MediaFileRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MediaContentService {

    private final MediaFileRepository mediaFileRepository;
    private final MediaStorageService storage;

    public MediaContentService(
            MediaFileRepository mediaFileRepository,
            MediaStorageService storage) {
        this.mediaFileRepository = mediaFileRepository;
        this.storage = storage;
    }

    @Transactional(readOnly = true)
    public MediaContent load(UUID mediaId) {
        MediaFile media = mediaFileRepository.findById(mediaId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe un medio con id " + mediaId));
        Path path = storage.resolve(media.getStoragePath());
        if (!Files.isRegularFile(path)) {
            throw new ResourceNotFoundException(
                    "El archivo del medio no está disponible");
        }
        return new MediaContent(
                media.getFileName(), media.getMimeType(), media.getSizeBytes(), path);
    }

    public record MediaContent(
            String fileName, String mimeType, long sizeBytes, Path path) {
    }
}
