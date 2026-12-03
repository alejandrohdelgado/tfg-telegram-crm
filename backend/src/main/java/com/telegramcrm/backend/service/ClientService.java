package com.telegramcrm.backend.service;

import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.MessageSender;
import com.telegramcrm.backend.exception.DuplicateClientException;
import com.telegramcrm.backend.exception.ResourceNotFoundException;
import com.telegramcrm.backend.repository.ClientRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClientService {

    private final ClientRepository clientRepository;

    public ClientService(ClientRepository clientRepository) {
        this.clientRepository = clientRepository;
    }

    @Transactional
    public Client createClient(Long telegramChatId, String name) {
        if (telegramChatId == null) {
            throw new IllegalArgumentException("telegramChatId es obligatorio");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name es obligatorio");
        }
        if (clientRepository.existsByTelegramChatId(telegramChatId)) {
            throw new DuplicateClientException(telegramChatId);
        }
        return clientRepository.save(new Client(telegramChatId, name.trim()));
    }

    @Transactional(readOnly = true)
    public Optional<Client> findByTelegramChatId(Long telegramChatId) {
        return clientRepository.findByTelegramChatId(telegramChatId);
    }

    @Transactional(readOnly = true)
    public Client getByTelegramChatId(Long telegramChatId) {
        return findByTelegramChatId(telegramChatId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe un cliente con telegram_chat_id " + telegramChatId));
    }

    @Transactional(readOnly = true)
    public Client getById(UUID id) {
        return clientRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No existe un cliente con id " + id));
    }

    @Transactional(readOnly = true)
    public List<Client> listClients() {
        return clientRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<ClientSummary> listSummaries() {
        return clientRepository.findClientSummaries(MessageSender.CLIENT);
    }
}
