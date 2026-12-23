package com.telegramcrm.backend.service.media;

import com.telegramcrm.backend.config.MediaProperties;
import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.MediaFile;
import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.exception.MediaTooLargeException;
import com.telegramcrm.backend.exception.MediaTypeNotAllowedException;
import com.telegramcrm.backend.repository.MediaFileRepository;
import com.telegramcrm.backend.service.ClientService;
import com.telegramcrm.backend.service.MessageService;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class MediaSendService {

    private final ClientService clientService;
    private final MessageService messageService;
    private final MediaStorageService storage;
    private final MediaFileRepository mediaFileRepository;
    private final MediaProperties properties;
    private final Clock clock;

    public MediaSendService(
            ClientService clientService,
            MessageService messageService,
            MediaStorageService storage,
            MediaFileRepository mediaFileRepository,
            MediaProperties properties,
            Clock clock) {
        this.clientService = clientService;
        this.messageService = messageService;
        this.storage = storage;
        this.mediaFileRepository = mediaFileRepository;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public Message send(UUID clientId, MultipartFile file, String caption) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("file es obligatorio");
        }
        if (file.getSize() > properties.maxUploadBytes()) {
            throw new MediaTooLargeException();
        }
        String mimeType = file.getContentType();
        if (mimeType == null || !properties.allowedMimeTypes().contains(mimeType)) {
            throw new MediaTypeNotAllowedException();
        }
        Client client = clientService.getById(clientId);
        String content = caption != null && !caption.isBlank()
                ? caption.trim()
                : defaultLabel(mimeType, file.getOriginalFilename());
        Message message = messageService.recordAdvisorMessage(clientId, content);
        Path temp = null;
        try {
            temp = storage.createTempFile();
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, temp, StandardCopyOption.REPLACE_EXISTING);
            }
            String relative = storage.store(
                    temp, extensionFor(mimeType), OffsetDateTime.now(clock));
            MediaFile media = new MediaFile(
                    message,
                    client,
                    MediaIngestionService.safeFileName(file.getOriginalFilename()),
                    mimeType,
                    file.getSize(),
                    relative);
            mediaFileRepository.save(media);
            message.setMedia(media);
            return message;
        } catch (IOException ex) {
            if (temp != null) {
                storage.deleteQuietly(temp);
            }
            throw new IllegalStateException("No se pudo guardar el archivo");
        }
    }

    private static String defaultLabel(String mimeType, String fileName) {
        String label = switch (com.telegramcrm.backend.domain.MediaKind
                .fromMimeType(mimeType)) {
            case PHOTO -> "Foto";
            case AUDIO -> "Nota de voz";
            case DOCUMENT -> "Documento";
        };
        return label + ": " + MediaIngestionService.safeFileName(fileName);
    }

    private static String extensionFor(String mime) {
        return switch (mime) {
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            case "application/pdf" -> ".pdf";
            case "audio/ogg" -> ".ogg";
            case "audio/mpeg" -> ".mp3";
            case "audio/mp4" -> ".m4a";
            case "text/plain" -> ".txt";
            default -> ".bin";
        };
    }
}
