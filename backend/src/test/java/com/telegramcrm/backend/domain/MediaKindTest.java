package com.telegramcrm.backend.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MediaKindTest {

    @Test
    void mapsMimeTypes() {
        assertThat(MediaKind.fromMimeType("image/png")).isEqualTo(MediaKind.PHOTO);
        assertThat(MediaKind.fromMimeType("audio/ogg")).isEqualTo(MediaKind.AUDIO);
        assertThat(MediaKind.fromMimeType("application/pdf"))
                .isEqualTo(MediaKind.DOCUMENT);
    }
}
