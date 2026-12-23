package com.telegramcrm.backend.service.media;

import com.telegramcrm.backend.config.MediaProperties;
import com.telegramcrm.backend.domain.BusinessConnection;
import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.MediaFile;
import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.repository.MediaFileRepository;
import com.telegramcrm.backend.service.ClientService;
import com.telegramcrm.backend.service.MessageService;
import com.telegramcrm.backend.service.TelegramOnboardingService;
import com.telegramcrm.backend.service.TelegramUpdateService;
import com.telegramcrm.backend.service.business.BusinessConnectionService;
import com.telegramcrm.backend.telegram.TelegramBotApiClient;
import com.telegramcrm.backend.telegram.TelegramDisplayName;
import com.telegramcrm.backend.telegram.TelegramFile;
import com.telegramcrm.backend.telegram.TelegramMedia;
import com.telegramcrm.backend.telegram.TelegramProfile;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MediaIngestionService {

    private static final Logger log =
            LoggerFactory.getLogger(MediaIngestionService.class);
    private static final int BUFFER = 8192;

    private final BusinessConnectionService connectionService;
    private final ClientService clientService;
    private final TelegramOnboardingService onboardingService;
    private final MessageService messageService;
    private final MediaFileRepository mediaFileRepository;
    private final MediaStorageService storage;
    private final TelegramBotApiClient botApiClient;
    private final MediaProperties properties;
    private final TelegramUpdateService updateService;
    private final Clock clock;

    public MediaIngestionService(
            BusinessConnectionService connectionService,
            ClientService clientService,
            TelegramOnboardingService onboardingService,
            MessageService messageService,
            MediaFileRepository mediaFileRepository,
            MediaStorageService storage,
            TelegramBotApiClient botApiClient,
            MediaProperties properties,
            TelegramUpdateService updateService,
            Clock clock) {
        this.connectionService = connectionService;
        this.clientService = clientService;
        this.onboardingService = onboardingService;
        this.messageService = messageService;
        this.mediaFileRepository = mediaFileRepository;
        this.storage = storage;
        this.botApiClient = botApiClient;
        this.properties = properties;
        this.updateService = updateService;
        this.clock = clock;
    }

    @Transactional
    public void handle(
            long updateId,
            long chatId,
            String businessConnectionId,
            long fromId,
            TelegramProfile profile,
            TelegramMedia media) {
        BusinessConnection connection = null;
        Client client;
        if (businessConnectionId != null) {
            connection = connectionService.resolve(businessConnectionId);
            if (fromId == connection.getUserId()) {
                updateService.markProcessed(updateId, "IGNORED_ADVISOR");
                return;
            }
            client = clientService.findOrCreateBusinessClient(
                    connection, chatId, TelegramDisplayName.of(chatId, profile));
        } else {
            client = onboardingService.onboard(chatId, profile, false);
        }

        if (!properties.allowedMimeTypes().contains(media.mimeType())) {
            reject(updateId, chatId, connection, "El tipo de archivo no está permitido");
            return;
        }
        if (media.fileSize() != null
                && media.fileSize() > properties.maxDownloadBytes()) {
            reject(updateId, chatId, connection, "El archivo es demasiado grande");
            return;
        }
        if (media.fileUniqueId() != null
                && mediaFileRepository.findByClientIdAndFileUniqueId(
                        client.getId(), media.fileUniqueId()).isPresent()) {
            ack(chatId, connection, "Ya teníamos ese archivo");
            updateService.markProcessed(updateId, "MEDIA_DUPLICATE");
            return;
        }

        Path temp = null;
        try {
            TelegramFile file = botApiClient.getFile(media.fileId());
            if (file.fileSize() != null
                    && file.fileSize() > properties.maxDownloadBytes()) {
                reject(updateId, chatId, connection, "El archivo es demasiado grande");
                return;
            }
            Resource resource = botApiClient.downloadFile(file.filePath());
            temp = storage.createTempFile();
            DownloadResult result = copy(resource, temp, properties.maxDownloadBytes());
            if (result == null) {
                storage.deleteQuietly(temp);
                reject(updateId, chatId, connection, "El archivo es demasiado grande");
                return;
            }
            if (mediaFileRepository.findByClientIdAndSha256(
                    client.getId(), result.sha256()).isPresent()) {
                storage.deleteQuietly(temp);
                ack(chatId, connection, "Ya teníamos ese archivo");
                updateService.markProcessed(updateId, "MEDIA_DUPLICATE");
                return;
            }
            String relative = storage.store(
                    temp, extensionFor(media.mimeType()), OffsetDateTime.now(clock));
            Message message = messageService.recordClientMessage(
                    client.getId(), contentOf(media));
            MediaFile saved = new MediaFile(
                    message, client, safeFileName(media.fileName()),
                    media.mimeType(), result.size(), relative);
            saved.setTelegramFileId(media.fileId());
            saved.setFileUniqueId(media.fileUniqueId());
            saved.setSha256(result.sha256());
            mediaFileRepository.save(saved);
            ack(chatId, connection, "Archivo recibido");
            updateService.markProcessed(updateId, "MEDIA_" + media.kind());
        } catch (Exception ex) {
            if (temp != null) {
                storage.deleteQuietly(temp);
            }
            log.warn("No se pudo procesar el medio: {}", ex.getClass().getName());
            ack(chatId, connection, "No se pudo recibir el archivo");
            updateService.markProcessed(updateId, "MEDIA_ERROR");
        }
    }

    private DownloadResult copy(Resource resource, Path destination, long maxBytes)
            throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        long total = 0;
        try (InputStream in = resource.getInputStream();
                OutputStream out = Files.newOutputStream(destination)) {
            byte[] buffer = new byte[BUFFER];
            int read;
            while ((read = in.read(buffer)) != -1) {
                total += read;
                if (total > maxBytes) {
                    return null;
                }
                digest.update(buffer, 0, read);
                out.write(buffer, 0, read);
            }
        }
        return total == 0
                ? null
                : new DownloadResult(total, HexFormat.of().formatHex(digest.digest()));
    }

    private void reject(
            long updateId, long chatId, BusinessConnection connection, String reason) {
        ack(chatId, connection, reason);
        updateService.markProcessed(updateId, "MEDIA_REJECTED");
    }

    private void ack(long chatId, BusinessConnection connection, String text) {
        try {
            if (connection != null) {
                botApiClient.sendBusinessMessage(
                        connection.getBusinessConnectionId(), chatId, text);
            } else {
                botApiClient.sendMessage(chatId, text);
            }
        } catch (RuntimeException ex) {
            log.warn("No se pudo confirmar el medio: {}", ex.getClass().getName());
        }
    }

    static String safeFileName(String name) {
        if (name == null || name.isBlank()) return "archivo";
        try {
            String base = Path.of(name).getFileName().toString()
                    .replaceAll("[\\p{Cntrl}]", "");
            if (base.isBlank()) return "archivo";
            return base.substring(0, Math.min(base.length(), 255));
        } catch (RuntimeException ex) {
            return "archivo";
        }
    }

    private static String contentOf(TelegramMedia media) {
        String caption = media.caption() == null ? null : media.caption().trim();
        if (caption != null && !caption.isBlank()) {
            return caption.length() > 4096 ? caption.substring(0, 4096) : caption;
        }
        String label = switch (media.kind()) {
            case PHOTO -> "Foto";
            case DOCUMENT -> "Documento";
            case AUDIO -> "Nota de voz";
        };
        return label + ": " + safeFileName(media.fileName());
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

    private record DownloadResult(long size, String sha256) {
    }
}
