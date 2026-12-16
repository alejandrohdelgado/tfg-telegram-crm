package com.telegramcrm.backend.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class TelegramUpdateServiceTest {

    @Autowired
    private TelegramUpdateService service;

    @Test
    void firstClaimSucceedsAndDuplicateIsRejected() {
        long updateId = 990001L;

        assertThat(service.claim(updateId)).isTrue();
        assertThat(service.claim(updateId)).isFalse();
    }

    @Test
    void marksOutcomeAfterClaim() {
        long updateId = 990002L;

        assertThat(service.claim(updateId)).isTrue();
        service.markProcessed(updateId, "IGNORED");

        assertThat(service.findOutcome(updateId)).contains("IGNORED");
    }
}
