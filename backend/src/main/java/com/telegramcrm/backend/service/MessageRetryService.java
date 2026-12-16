package com.telegramcrm.backend.service;

import com.telegramcrm.backend.config.TelegramProperties;
import com.telegramcrm.backend.domain.MessageDeliveryStatus;
import com.telegramcrm.backend.domain.MessageRetryState;
import com.telegramcrm.backend.repository.MessageRepository;
import com.telegramcrm.backend.repository.MessageRetryRepository;
import com.telegramcrm.backend.service.event.MessageDeliveryStatusChangedEvent;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MessageRetryService {

    private final MessageRetryRepository repository;
    private final MessageRepository messageRepository;
    private final TelegramProperties properties;
    private final ApplicationEventPublisher eventPublisher;

    public MessageRetryService(
            MessageRetryRepository repository,
            MessageRepository messageRepository,
            TelegramProperties properties,
            ApplicationEventPublisher eventPublisher) {
        this.repository = repository;
        this.messageRepository = messageRepository;
        this.properties = properties;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public void recordFailure(UUID messageId, String errorCode, Integer retryAfterSeconds) {
        MessageRetryState state = repository.findById(messageId)
                .orElseGet(() -> new MessageRetryState(messageId));
        OffsetDateTime now = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
        long delayMs = retryAfterSeconds != null
                ? retryAfterSeconds * 1000L
                : backoffMs(state.getCycleAttemptCount());
        state.recordAttempt(now, now.plusNanos(delayMs * 1_000_000), errorCode);
        repository.save(state);
    }

    @Transactional
    public void recordSuccess(UUID messageId) {
        repository.findById(messageId).ifPresent(state -> {
            state.markSent();
            repository.save(state);
        });
    }

    @Transactional(readOnly = true)
    public List<MessageRetryState> findDue() {
        return repository.findByCycleStatusAndNextAttemptAtLessThanEqual(
                "PENDING", OffsetDateTime.now());
    }

    @Transactional
    public void markExhausted(UUID messageId) {
        repository.findById(messageId).ifPresent(state -> {
            state.markFailed();
            repository.save(state);
            messageRepository.findById(messageId).ifPresent(message -> {
                message.setDeliveryStatus(MessageDeliveryStatus.FAILED);
                messageRepository.save(message);
            });
            eventPublisher.publishEvent(new MessageDeliveryStatusChangedEvent(messageId));
        });
    }

    @Transactional
    public void resetCycle(UUID messageId) {
        MessageRetryState state = repository.findById(messageId)
                .orElseGet(() -> new MessageRetryState(messageId));
        state.resetCycle(OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS));
        repository.save(state);
    }

    private long backoffMs(int attemptsSoFar) {
        long delay = properties.retryInitialDelayMs() * (1L << Math.min(attemptsSoFar, 10));
        return Math.min(delay, properties.retryMaxDelayMs());
    }
}
