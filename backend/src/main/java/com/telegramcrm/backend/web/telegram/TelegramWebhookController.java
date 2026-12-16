package com.telegramcrm.backend.web.telegram;

import com.telegramcrm.backend.config.TelegramProperties;
import com.telegramcrm.backend.exception.WebhookUnauthorizedException;
import com.telegramcrm.backend.service.TelegramMessageService;
import com.telegramcrm.backend.service.TelegramUpdateService;
import com.telegramcrm.backend.telegram.TelegramIncomingMessage;
import com.telegramcrm.backend.telegram.TelegramProfile;
import com.telegramcrm.backend.web.telegram.TelegramWebhookDtos.TelegramMessageRequest;
import com.telegramcrm.backend.web.telegram.TelegramWebhookDtos.TelegramUpdateRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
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
    private final TelegramProperties properties;

    public TelegramWebhookController(
            TelegramUpdateService updateService,
            TelegramMessageService messageService,
            TelegramProperties properties) {
        this.updateService = updateService;
        this.messageService = messageService;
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
        TelegramMessageRequest message = request.message();
        if (message == null || message.chat() == null
                || message.chat().id() == null
                || !"private".equals(message.chat().type())) {
            updateService.markProcessed(request.updateId(), "IGNORED");
            return ResponseEntity.ok().build();
        }
        messageService.handle(request.updateId(), new TelegramIncomingMessage(
                message.chat().id(),
                message.text(),
                new TelegramProfile(
                        message.from() != null ? message.from().firstName() : null,
                        message.from() != null ? message.from().lastName() : null,
                        message.from() != null ? message.from().username() : null)));
        return ResponseEntity.ok().build();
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
