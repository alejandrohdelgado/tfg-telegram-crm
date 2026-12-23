package com.telegramcrm.backend.web.dto;

import com.telegramcrm.backend.domain.MediaKind;
import java.util.UUID;

public record MediaResponse(
        UUID id,
        MediaKind kind,
        String fileName,
        String mimeType,
        long sizeBytes,
        String url) {
}
