package com.telegramcrm.backend.web.telegram;

import com.telegramcrm.backend.config.TelegramProperties;
import com.telegramcrm.backend.exception.WebhookUnauthorizedException;
import com.telegramcrm.backend.service.CallbackService;
import com.telegramcrm.backend.service.ContactService;
import com.telegramcrm.backend.service.media.MediaIngestionService;
import com.telegramcrm.backend.service.TelegramMessageService;
import com.telegramcrm.backend.service.TelegramUpdateService;
import com.telegramcrm.backend.service.business.BusinessConnectionService;
import com.telegramcrm.backend.service.business.BusinessDeletionService;
import com.telegramcrm.backend.service.business.BusinessMessageService;
import com.telegramcrm.backend.telegram.TelegramBusinessContact;
import com.telegramcrm.backend.telegram.TelegramCallback;
import com.telegramcrm.backend.telegram.TelegramContact;
import com.telegramcrm.backend.telegram.TelegramDeletedMessages;
import com.telegramcrm.backend.telegram.TelegramMedia;
import com.telegramcrm.backend.telegram.TelegramIncomingMessage;
import com.telegramcrm.backend.telegram.TelegramProfile;
import com.telegramcrm.backend.domain.MediaKind;
import com.telegramcrm.backend.web.telegram.TelegramWebhookDtos.TelegramBusinessConnectionRequest;
import com.telegramcrm.backend.web.telegram.TelegramWebhookDtos.TelegramDocumentRequest;
import com.telegramcrm.backend.web.telegram.TelegramWebhookDtos.TelegramPhotoSizeRequest;
import com.telegramcrm.backend.web.telegram.TelegramWebhookDtos.TelegramVoiceRequest;
import com.telegramcrm.backend.web.telegram.TelegramWebhookDtos.TelegramBusinessMessageRequest;
import com.telegramcrm.backend.web.telegram.TelegramWebhookDtos.TelegramCallbackQueryRequest;
import com.telegramcrm.backend.web.telegram.TelegramWebhookDtos.TelegramDeletedBusinessMessagesRequest;
import com.telegramcrm.backend.web.telegram.TelegramWebhookDtos.TelegramMessageRequest;
import com.telegramcrm.backend.web.telegram.TelegramWebhookDtos.TelegramUserRequest;
import com.telegramcrm.backend.web.telegram.TelegramWebhookDtos.TelegramUpdateRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Comparator;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/telegram")
public class TelegramWebhookController {

    public static final String SECRET_HEADER = "X-Telegram-Bot-Api-Secret-Token";

    private final TelegramUpdateService updateService;
    private final TelegramMessageService messageService;
    private final BusinessConnectionService businessConnectionService;
    private final BusinessMessageService businessMessageService;
    private final BusinessDeletionService businessDeletionService;
    private final CallbackService callbackService;
    private final ContactService contactService;
    private final MediaIngestionService mediaIngestionService;
    private final TelegramProperties properties;

    public TelegramWebhookController(
            TelegramUpdateService updateService,
            TelegramMessageService messageService,
            BusinessConnectionService businessConnectionService,
            BusinessMessageService businessMessageService,
            BusinessDeletionService businessDeletionService,
            CallbackService callbackService,
            ContactService contactService,
            MediaIngestionService mediaIngestionService,
            TelegramProperties properties) {
        this.updateService = updateService;
        this.messageService = messageService;
        this.businessConnectionService = businessConnectionService;
        this.businessMessageService = businessMessageService;
        this.businessDeletionService = businessDeletionService;
        this.callbackService = callbackService;
        this.contactService = contactService;
        this.mediaIngestionService = mediaIngestionService;
        this.properties = properties;
    }

    @PostMapping("/webhook")
    @Transactional
    public ResponseEntity<Void> receive(
            @RequestHeader(name = SECRET_HEADER, required = false) String secret,
            @RequestBody TelegramUpdateRequest request) {
        requireValidSecret(secret);
        if (request.updateId() == null) {
            throw new IllegalArgumentException("update_id es obligatorio");
        }
        if (!updateService.claim(request.updateId())) {
            return ResponseEntity.ok().build();
        }
        if (request.businessConnection() != null) {
            handleBusinessConnection(request.updateId(), request.businessConnection());
            return ResponseEntity.ok().build();
        }
        if (request.businessMessage() != null) {
            handleBusinessMessage(request.updateId(), request.businessMessage());
            return ResponseEntity.ok().build();
        }
        if (request.deletedBusinessMessages() != null) {
            handleDeletedBusinessMessages(
                    request.updateId(), request.deletedBusinessMessages());
            return ResponseEntity.ok().build();
        }
        if (request.callbackQuery() != null) {
            handleCallbackQuery(request.updateId(), request.callbackQuery());
            return ResponseEntity.ok().build();
        }
        TelegramMessageRequest message = request.message();
        if (message == null || message.chat() == null
                || message.chat().id() == null
                || !"private".equals(message.chat().type())) {
            updateService.markProcessed(request.updateId(), "IGNORED");
            return ResponseEntity.ok().build();
        }
        if (message.contact() != null) {
            contactService.handle(request.updateId(), new TelegramContact(
                    message.chat().id(),
                    message.from() != null && message.from().id() != null
                            ? message.from().id() : 0L,
                    message.businessConnectionId(),
                    message.contact().userId(),
                    message.contact().phoneNumber(),
                    profileOf(message.from())));
            return ResponseEntity.ok().build();
        }
        TelegramMedia media = mediaOf(
                message.document(), message.photo(), message.voice(), message.caption());
        if (media != null) {
            mediaIngestionService.handle(
                    request.updateId(),
                    message.chat().id(),
                    message.businessConnectionId(),
                    fromId(message.from()),
                    profileOf(message.from()),
                    media);
            return ResponseEntity.ok().build();
        }
        messageService.handle(request.updateId(), new TelegramIncomingMessage(
                message.chat().id(),
                message.text(),
                profileOf(message.from())));
        return ResponseEntity.ok().build();
    }

    private void handleBusinessConnection(
            long updateId,
            TelegramBusinessConnectionRequest connection) {
        if (connection.id() == null
                || connection.user() == null
                || connection.user().id() == null) {
            throw new IllegalArgumentException("La conexión Business no es válida");
        }
        businessConnectionService.upsert(
                connection.id(),
                connection.user().id(),
                connection.user().username(),
                Boolean.TRUE.equals(connection.isEnabled()),
                Boolean.TRUE.equals(connection.canReply()));
        updateService.markProcessed(updateId, "BUSINESS_CONNECTION");
    }

    private void handleBusinessMessage(
            long updateId,
            TelegramBusinessMessageRequest message) {
        if (message.businessConnectionId() == null
                || message.chat() == null
                || message.chat().id() == null) {
            updateService.markProcessed(updateId, "IGNORED");
            return;
        }
        if (!"private".equals(message.chat().type())) {
            updateService.markProcessed(updateId, "IGNORED");
            return;
        }
        if (message.contact() != null) {
            contactService.handle(updateId, new TelegramContact(
                    message.chat().id(),
                    message.from() != null && message.from().id() != null
                            ? message.from().id() : 0L,
                    message.businessConnectionId(),
                    message.contact().userId(),
                    message.contact().phoneNumber(),
                    profileOf(message.from())));
            return;
        }
        TelegramMedia media = mediaOf(
                message.document(), message.photo(), message.voice(), message.caption());
        if (media != null) {
            mediaIngestionService.handle(
                    updateId,
                    message.chat().id(),
                    message.businessConnectionId(),
                    fromId(message.from()),
                    profileOf(message.from()),
                    media);
            return;
        }
        businessMessageService.handle(updateId, new TelegramBusinessContact(
                message.businessConnectionId(),
                message.chat().id(),
                message.from() != null && message.from().id() != null
                        ? message.from().id()
                        : 0L,
                message.messageId(),
                message.text(),
                new TelegramProfile(
                        message.from() != null ? message.from().firstName() : null,
                        message.from() != null ? message.from().lastName() : null,
                        message.from() != null ? message.from().username() : null)));
    }

    private void handleDeletedBusinessMessages(
            long updateId,
            TelegramDeletedBusinessMessagesRequest deleted) {
        if (deleted.businessConnectionId() == null
                || deleted.chat() == null
                || deleted.chat().id() == null) {
            updateService.markProcessed(updateId, "IGNORED");
            return;
        }
        businessDeletionService.markDeleted(new TelegramDeletedMessages(
                deleted.businessConnectionId(),
                deleted.chat().id(),
                deleted.messageIds()));
        updateService.markProcessed(updateId, "DELETED");
    }

    private void handleCallbackQuery(
            long updateId,
            TelegramCallbackQueryRequest query) {
        if (query.id() == null
                || query.data() == null
                || query.message() == null
                || query.message().chat() == null
                || query.message().chat().id() == null) {
            throw new IllegalArgumentException("El callback no es válido");
        }
        callbackService.handle(updateId, new TelegramCallback(
                query.id(),
                query.message().chat().id(),
                query.from() != null && query.from().id() != null
                        ? query.from().id()
                        : 0L,
                query.message().businessConnectionId(),
                query.data(),
                new TelegramProfile(
                        query.from() != null ? query.from().firstName() : null,
                        query.from() != null ? query.from().lastName() : null,
                        query.from() != null ? query.from().username() : null)));
    }

    private static long fromId(TelegramUserRequest from) {
        return from != null && from.id() != null ? from.id() : 0L;
    }

    private static TelegramMedia mediaOf(
            TelegramDocumentRequest document,
            java.util.List<TelegramPhotoSizeRequest> photo,
            TelegramVoiceRequest voice,
            String caption) {
        if (document != null) {
            return new TelegramMedia(
                    document.fileId(), document.fileUniqueId(), document.fileSize(),
                    document.fileName(), document.mimeType(), MediaKind.DOCUMENT, caption);
        }
        if (photo != null && !photo.isEmpty()) {
            TelegramPhotoSizeRequest largest = photo.stream()
                    .max(Comparator.comparingLong(candidate ->
                            (long) (candidate.width() == null ? 0 : candidate.width())
                                    * (candidate.height() == null ? 0 : candidate.height())))
                    .orElseThrow();
            return new TelegramMedia(
                    largest.fileId(), largest.fileUniqueId(), largest.fileSize(),
                    "foto.jpg", "image/jpeg", MediaKind.PHOTO, caption);
        }
        if (voice != null) {
            return new TelegramMedia(
                    voice.fileId(), voice.fileUniqueId(), voice.fileSize(),
                    "voz.ogg",
                    voice.mimeType() != null ? voice.mimeType() : "audio/ogg",
                    MediaKind.AUDIO, caption);
        }
        return null;
    }

    private static TelegramProfile profileOf(TelegramUserRequest from) {
        return new TelegramProfile(
                from != null ? from.firstName() : null,
                from != null ? from.lastName() : null,
                from != null ? from.username() : null);
    }

    private void requireValidSecret(String provided) {
        String expected = properties.webhookSecret();
        if (expected == null || expected.isBlank() || provided == null
                || !MessageDigest.isEqual(
                        expected.getBytes(StandardCharsets.UTF_8),
                        provided.getBytes(StandardCharsets.UTF_8))) {
            throw new WebhookUnauthorizedException();
        }
    }
}
