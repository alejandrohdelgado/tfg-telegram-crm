package com.telegramcrm.backend.service.business;

import com.telegramcrm.backend.domain.BusinessConnection;
import com.telegramcrm.backend.repository.BusinessConnectionRepository;
import com.telegramcrm.backend.service.event.BusinessConnectionChangedEvent;
import com.telegramcrm.backend.telegram.TelegramBotApiClient;
import com.telegramcrm.backend.telegram.TelegramBusinessConnection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BusinessConnectionService {

    private final BusinessConnectionRepository repository;
    private final TelegramBotApiClient botApiClient;
    private final ApplicationEventPublisher eventPublisher;

    public BusinessConnectionService(
            BusinessConnectionRepository repository,
            TelegramBotApiClient botApiClient,
            ApplicationEventPublisher eventPublisher) {
        this.repository = repository;
        this.botApiClient = botApiClient;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public BusinessConnection upsert(
            String businessConnectionId,
            Long userId,
            String username,
            boolean enabled,
            boolean canReply) {
        BusinessConnection connection = repository
                .findByBusinessConnectionId(businessConnectionId)
                .orElseGet(() -> new BusinessConnection(
                        businessConnectionId, userId, username));
        // La lectura depende del derecho del bot en BotFather; si no lo tiene,
        // los recibos fallarán y se degradarán sin bloquear.
        connection.updatePermissions(enabled, canReply, true);
        BusinessConnection saved = repository.save(connection);
        eventPublisher.publishEvent(new BusinessConnectionChangedEvent(saved.getId()));
        return saved;
    }

    @Transactional
    public BusinessConnection resolve(String businessConnectionId) {
        return repository.findByBusinessConnectionId(businessConnectionId)
                .orElseGet(() -> {
                    TelegramBusinessConnection remote =
                            botApiClient.getBusinessConnection(businessConnectionId);
                    if (remote.user() == null || remote.user().id() == null) {
                        throw new IllegalStateException(
                                "La conexión Business no tiene usuario asociado");
                    }
                    return upsert(
                            remote.id(),
                            remote.user().id(),
                            remote.user().username(),
                            remote.enabled(),
                            Boolean.TRUE.equals(remote.canReply()));
                });
    }

    @Transactional(readOnly = true)
    public List<BusinessConnection> findAll() {
        return repository.findAllByOrderByUpdatedAtDesc();
    }

    @Transactional(readOnly = true)
    public Optional<BusinessConnection> findById(UUID id) {
        return repository.findById(id);
    }
}
