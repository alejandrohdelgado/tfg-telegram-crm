package com.telegramcrm.backend.service;

import com.telegramcrm.backend.domain.BusinessConnection;
import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.MenuAction;
import com.telegramcrm.backend.service.business.BusinessConnectionService;
import com.telegramcrm.backend.telegram.TelegramBotApiClient;
import com.telegramcrm.backend.telegram.TelegramCallback;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CallbackService {

    private static final Logger log = LoggerFactory.getLogger(CallbackService.class);

    private final ClientService clientService;
    private final BusinessConnectionService connectionService;
    private final MessageService messageService;
    private final TelegramBotApiClient botApiClient;
    private final TelegramUpdateService updateService;

    public CallbackService(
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
    public void handle(long updateId, TelegramCallback callback) {
        Optional<MenuAction> action = MenuAction.fromCode(callback.data());
        String response = action.map(MenuAction::response)
                .orElse("Opción no disponible. Escribe tu consulta y te ayudamos.");
        try {
            botApiClient.answerCallbackQuery(callback.callbackQueryId(), response);
        } catch (RuntimeException ex) {
            log.warn("No se pudo responder al callback: {}", ex.getClass().getName());
        }
        findClient(callback).ifPresent(client ->
                messageService.recordClientMessage(
                        client.getId(),
                        action.map(MenuAction::label).orElse("Opción no disponible")));
        try {
            botApiClient.sendMessage(callback.chatId(), response);
        } catch (RuntimeException ex) {
            log.warn("No se pudo confirmar el menú: {}", ex.getClass().getName());
        }
        updateService.markProcessed(
                updateId,
                action.map(value -> "MENU_" + value.name()).orElse("MENU_UNKNOWN"));
    }

    private Optional<Client> findClient(TelegramCallback callback) {
        if (callback.businessConnectionId() != null) {
            BusinessConnection connection = connectionService.resolve(
                    callback.businessConnectionId());
            return clientService.findBusinessClient(
                    callback.chatId(), connection.getId());
        }
        return clientService.findByTelegramChatId(callback.chatId());
    }
}
