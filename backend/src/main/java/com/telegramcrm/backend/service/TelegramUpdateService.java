package com.telegramcrm.backend.service;

import com.telegramcrm.backend.repository.TelegramUpdateRepository;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TelegramUpdateService {

    private final TelegramUpdateRepository repository;

    public TelegramUpdateService(TelegramUpdateRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public boolean claim(long updateId) {
        return repository.claim(updateId) == 1;
    }

    @Transactional
    public void markProcessed(long updateId, String outcome) {
        repository.findById(updateId).ifPresent(update -> update.markProcessed(
                OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS), outcome));
    }

    @Transactional(readOnly = true)
    public Optional<String> findOutcome(long updateId) {
        return repository.findById(updateId)
                .map(update -> update.getOutcome());
    }
}
