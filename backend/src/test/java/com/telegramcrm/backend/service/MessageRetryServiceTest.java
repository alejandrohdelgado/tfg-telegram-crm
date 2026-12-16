package com.telegramcrm.backend.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.repository.MessageRetryRepository;
import java.time.Duration;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class MessageRetryServiceTest {

    @Autowired
    private MessageRetryService retryService;

    @Autowired
    private MessageRetryRepository retryRepository;

    @Autowired
    private ClientService clientService;

    @Autowired
    private MessageService messageService;

    private Message message;

    @BeforeEach
    void setUp() {
        Client client = clientService.createClient(960001L, "Ana");
        message = messageService.recordAdvisorMessage(client.getId(), "Hola");
    }

    @Test
    void recordsAttemptsWithBackoff() {
        retryService.recordFailure(message.getId(), "429", null);
        var first = retryRepository.findById(message.getId()).orElseThrow();

        assertThat(first.getCycleAttemptCount()).isEqualTo(1);
        assertThat(first.getCycleStatus()).isEqualTo("PENDING");
        assertThat(first.getNextAttemptAt()).isAfter(OffsetDateTime.now());

        retryService.recordFailure(message.getId(), "500", null);
        var second = retryRepository.findById(message.getId()).orElseThrow();

        assertThat(second.getCycleAttemptCount()).isEqualTo(2);
    }

    @Test
    void respectsRetryAfterFromTelegram() {
        OffsetDateTime before = OffsetDateTime.now();

        retryService.recordFailure(message.getId(), "429", 7);

        OffsetDateTime next = retryRepository.findById(message.getId())
                .orElseThrow().getNextAttemptAt();
        assertThat(Duration.between(before, next)).isBetween(
                Duration.ofSeconds(6), Duration.ofSeconds(8));
    }

    @Test
    void marksCycleAsSentOnSuccess() {
        retryService.recordFailure(message.getId(), "500", null);

        retryService.recordSuccess(message.getId());

        var state = retryRepository.findById(message.getId()).orElseThrow();
        assertThat(state.getCycleStatus()).isEqualTo("SENT");
        assertThat(state.getNextAttemptAt()).isNull();
    }
}
