package com.telegramcrm.backend.telegram;

import com.telegramcrm.backend.domain.MediaKind;

public record TelegramMedia(
        String fileId,
        String fileUniqueId,
        Long fileSize,
        String fileName,
        String mimeType,
        MediaKind kind,
        String caption) {
}
