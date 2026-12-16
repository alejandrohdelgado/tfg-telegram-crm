package com.telegramcrm.backend.telegram;

import com.telegramcrm.backend.config.TelegramProperties;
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
                "reply_markup", Map.of(
                        "keyboard", List.of(
                                List.of("Tengo una consulta"),
                                List.of("Quiero hablar con el asesor")),
                        "resize_keyboard", true,
                        "one_time_keyboard", false)));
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
