package com.telegramcrm.backend.service;

import com.telegramcrm.backend.domain.BusinessConnection;
import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.ConversationChannel;
import com.telegramcrm.backend.domain.MessageSender;
import com.telegramcrm.backend.exception.DuplicateClientException;
import com.telegramcrm.backend.exception.ResourceNotFoundException;
import com.telegramcrm.backend.repository.ClientRepository;
import com.telegramcrm.backend.service.business.BusinessReplyPolicy;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClientService {

    private final ClientRepository clientRepository;
    private final Clock clock;

    public ClientService(ClientRepository clientRepository, Clock clock) {
        this.clientRepository = clientRepository;
        this.clock = clock;
    }

    @Transactional
    public Client createClient(Long telegramChatId, String name) {
        return createClient(telegramChatId, name, null);
    }

    @Transactional
    public Client createClient(Long telegramChatId, String name, String origin) {
        if (telegramChatId == null) {
            throw new IllegalArgumentException("telegramChatId es obligatorio");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name es obligatorio");
        }
        if (clientRepository.existsByTelegramChatIdAndChannel(
                telegramChatId, ConversationChannel.BOT)) {
            throw new DuplicateClientException(telegramChatId);
        }
        Client client = new Client(telegramChatId, name.trim());
        client.setOrigin(origin);
        return clientRepository.save(client);
    }

    @Transactional
    public Client updateContactPhone(Client client, String phone) {
        client.setContactPhone(phone);
        return clientRepository.save(client);
    }

    @Transactional
    public Client keepOrSetOrigin(Client client, String origin) {
        if (origin != null && client.getOrigin() == null) {
            client.setOrigin(origin);
            return clientRepository.save(client);
        }
        return client;
    }

    @Transactional
    public Client findOrCreateBusinessClient(
            BusinessConnection connection,
            Long chatId,
            String name) {
        return clientRepository
                .findByTelegramChatIdAndBusinessConnectionId(chatId, connection.getId())
                .orElseGet(() -> clientRepository.save(new Client(
                        chatId, name, ConversationChannel.BUSINESS, connection)));
    }

    @Transactional(readOnly = true)
    public Optional<Client> findBusinessClient(Long chatId, UUID connectionId) {
        return clientRepository.findByTelegramChatIdAndBusinessConnectionId(
                chatId, connectionId);
    }

    @Transactional(readOnly = true)
    public Optional<Client> findByTelegramChatId(Long telegramChatId) {
        return clientRepository.findByTelegramChatIdAndChannel(
                telegramChatId, ConversationChannel.BOT);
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
        return clientRepository.findClientSummaries(
                MessageSender.CLIENT,
                OffsetDateTime.now(clock).minus(BusinessReplyPolicy.REPLY_WINDOW),
                ConversationChannel.BOT);
    }
}
