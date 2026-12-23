package com.telegramcrm.backend.service;

import com.telegramcrm.backend.domain.BusinessConnection;
import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.service.business.BusinessConnectionService;
import com.telegramcrm.backend.telegram.TelegramBotApiClient;
import com.telegramcrm.backend.telegram.TelegramContact;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ContactService {

    private static final Logger log = LoggerFactory.getLogger(ContactService.class);

    private final ClientService clientService;
    private final BusinessConnectionService connectionService;
    private final MessageService messageService;
    private final TelegramBotApiClient botApiClient;
    private final TelegramUpdateService updateService;

    public ContactService(
            ClientService clientService,
            BusinessConnectionService connectionService,
            MessageService messageService,
            TelegramBotApiClient botApiClient,
            TelegramUpdateService updateService) {
        this.clientService = clientService;
        this.connectionService = connectionService;
        this.messageService = messageService;
        this.botApiClient = botApiClient;
        this.updateService = updateService;
    }

    @Transactional
    public void handle(long updateId, TelegramContact incoming) {
        if (incoming.contactUserId() == null
                || incoming.fromId() == 0L
                || !incoming.contactUserId().equals(incoming.fromId())) {
            updateService.markProcessed(updateId, "IGNORED_CONTACT");
            return;
        }
        Client client = findClient(incoming).orElse(null);
        if (client == null) {
            updateService.markProcessed(updateId, "IGNORED_CONTACT");
            return;
        }
        String phone = normalize(incoming.phoneNumber());
        if (phone == null) {
            updateService.markProcessed(updateId, "IGNORED_CONTACT");
            return;
        }
        if (phone.equals(client.getContactPhone())) {
            updateService.markProcessed(updateId, "CONTACT_DUPLICATE");
            return;
        }
        clientService.updateContactPhone(client, phone);
        messageService.recordClientMessage(client.getId(), "Contacto compartido");
        try {
            botApiClient.sendMessage(
                    incoming.chatId(), "Gracias, hemos recibido tu contacto.");
        } catch (RuntimeException ex) {
            log.warn("No se pudo confirmar el contacto: {}", ex.getClass().getName());
        }
        updateService.markProcessed(updateId, "CONTACT");
    }

    private Optional<Client> findClient(TelegramContact incoming) {
        if (incoming.businessConnectionId() != null) {
            BusinessConnection connection = connectionService.resolve(
                    incoming.businessConnectionId());
            return clientService.findBusinessClient(
                    incoming.chatId(), connection.getId());
        }
        return clientService.findByTelegramChatId(incoming.chatId());
    }

    static String normalize(String raw) {
        if (raw == null) return null;
        String digits = raw.replaceAll("[^0-9+]", "");
        if (digits.startsWith("+")) {
            digits = "+" + digits.substring(1).replace("+", "");
        } else {
            digits = digits.replace("+", "");
        }
        long count = digits.chars().filter(Character::isDigit).count();
        if (count < 7 || digits.length() > 32) return null;
        return digits;
    }
}
