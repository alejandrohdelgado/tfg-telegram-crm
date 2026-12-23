package com.telegramcrm.backend.telegram;

import com.telegramcrm.backend.config.TelegramProperties;
import com.telegramcrm.backend.domain.MenuAction;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class TelegramBotApiClient {
    private final TelegramProperties properties;
    private final RestClient restClient;

    public TelegramBotApiClient(
            TelegramProperties properties,
            RestClient.Builder builder) {
        this.properties = properties;
        this.restClient = builder.baseUrl(properties.apiBaseUrl()).build();
    }

    public TelegramApiResponse sendMessage(long chatId, String text) {
        return post("sendMessage", Map.of("chat_id", chatId, "text", text));
    }

    public TelegramApiResponse sendWelcome(long chatId, String text) {
        return post("sendMessage", Map.of(
                "chat_id", chatId,
                "text", text,
                "reply_markup", welcomeKeyboard()));
    }

    public TelegramApiResponse sendBusinessWelcome(
            String businessConnectionId, long chatId, String text) {
        return post("sendMessage", Map.of(
                "business_connection_id", businessConnectionId,
                "chat_id", chatId,
                "text", text,
                "reply_markup", welcomeKeyboard()));
    }

    public TelegramApiResponse sendChatAction(long chatId, String action) {
        return post("sendChatAction", Map.of(
                "chat_id", chatId,
                "action", action));
    }

    public TelegramApiResponse sendBusinessChatAction(
            String businessConnectionId, long chatId, String action) {
        return post("sendChatAction", Map.of(
                "business_connection_id", businessConnectionId,
                "chat_id", chatId,
                "action", action));
    }

    public TelegramApiResponse answerCallbackQuery(
            String callbackQueryId, String text) {
        return post("answerCallbackQuery", Map.of(
                "callback_query_id", callbackQueryId,
                "text", text));
    }

    private static Map<String, Object> welcomeKeyboard() {
        return Map.of("inline_keyboard", List.of(
                List.of(menuButton(MenuAction.CONSULTA)),
                List.of(menuButton(MenuAction.ASESOR))));
    }

    private static Map<String, String> menuButton(MenuAction action) {
        return Map.of("text", action.label(), "callback_data", action.code());
    }

    public TelegramApiResponse readBusinessMessage(
            String businessConnectionId, long chatId, long messageId) {
        return post("readBusinessMessage", Map.of(
                "business_connection_id", businessConnectionId,
                "chat_id", chatId,
                "message_id", messageId));
    }

    public TelegramApiResponse sendBusinessMessage(
            String businessConnectionId, long chatId, String text) {
        return post("sendMessage", Map.of(
                "business_connection_id", businessConnectionId,
                "chat_id", chatId,
                "text", text));
    }

    public TelegramApiResponse setMyCommands(List<Map<String, String>> commands) {
        return post("setMyCommands", Map.of("commands", commands));
    }

    public TelegramApiResponse setWebhook(String url, String secret, List<String> updates) {
        return post("setWebhook", Map.of(
                "url", url,
                "secret_token", secret,
                "allowed_updates", updates));
    }

    public TelegramBusinessConnection getBusinessConnection(String connectionId) {
        TelegramBusinessConnectionResponse response = restClient.post()
                .uri("/bot" + properties.botToken() + "/getBusinessConnection")
                .body(Map.of("business_connection_id", connectionId))
                .retrieve()
                .body(TelegramBusinessConnectionResponse.class);
        if (response == null || !response.ok() || response.result() == null) {
            throw new IllegalStateException("No se pudo obtener la conexión Business");
        }
        return response.result();
    }

    private TelegramApiResponse post(String method, Map<String, ?> body) {
        if (properties.botToken() == null || properties.botToken().isBlank()) {
            throw new IllegalStateException("Telegram bot token is not configured");
        }
        return restClient.post()
                .uri("/bot" + properties.botToken() + "/" + method)
                .body(body)
                .retrieve()
                .body(TelegramApiResponse.class);
    }
}
