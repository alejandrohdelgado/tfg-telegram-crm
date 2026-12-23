package com.telegramcrm.backend.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class DeepLinkServiceTest {

    @Autowired
    private DeepLinkService service;

    @Test
    void acceptsValidPayload() {
        assertThat(service.parseStartPayload("/start campana_2026"))
                .contains("campana_2026");
    }

    @Test
    void acceptsBotSuffixedCommand() {
        assertThat(service.parseStartPayload("/start@mi_bot abc-123"))
                .contains("abc-123");
    }

    @Test
    void rejectsEmptyPayload() {
        assertThat(service.parseStartPayload("/start")).isEmpty();
    }

    @Test
    void rejectsTooLongPayload() {
        assertThat(service.parseStartPayload("/start " + "a".repeat(65))).isEmpty();
    }

    @Test
    void rejectsInvalidCharacters() {
        assertThat(service.parseStartPayload("/start hola mundo!")).isEmpty();
    }

    @Test
    void ignoresOtherText() {
        assertThat(service.parseStartPayload("hola")).isEmpty();
    }
}
