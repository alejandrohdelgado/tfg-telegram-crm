package com.telegramcrm.backend.domain;

public enum MediaKind {
    PHOTO,
    DOCUMENT,
    AUDIO;

    public static MediaKind fromMimeType(String mimeType) {
        if (mimeType.startsWith("image/")) return PHOTO;
        if (mimeType.startsWith("audio/")) return AUDIO;
        return DOCUMENT;
    }
}
