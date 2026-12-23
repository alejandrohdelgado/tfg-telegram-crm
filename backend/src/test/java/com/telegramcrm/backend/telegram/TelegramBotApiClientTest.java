package com.telegramcrm.backend.telegram;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.sun.net.httpserver.HttpServer;
import com.telegramcrm.backend.config.TelegramProperties;
import com.telegramcrm.backend.domain.MediaKind;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

class TelegramBotApiClientTest {
    private MockRestServiceServer server;
    private TelegramBotApiClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        TelegramProperties properties = new TelegramProperties(
                "123:test", "", "https://api.telegram.org",
                "", "", "", 5, 1000, 60000, 1000, 1000);
        client = new TelegramBotApiClient(properties, builder);
    }

    @Test
    void sendsPlainTextAndParsesSuccessfulResponse() {
        server.expect(requestTo(
                        "https://api.telegram.org/bot123:test/sendMessage"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {"chat_id":42,"text":"Hola"}
                        """))
                .andRespond(withSuccess(
                        """
                        {"ok":true}
                        """,
                        MediaType.APPLICATION_JSON));

        assertTrue(client.sendMessage(42, "Hola").ok());
        server.verify();
    }

    @Test
    void sendsWelcomeWithInlineMenu() {
        server.expect(requestTo(
                        "https://api.telegram.org/bot123:test/sendMessage"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {
                          "chat_id": 42,
                          "text": "Bienvenida",
                          "reply_markup": {
                            "inline_keyboard": [
                              [{"text": "Tengo una consulta",
                                "callback_data": "menu:consulta"}],
                              [{"text": "Quiero hablar con el asesor",
                                "callback_data": "menu:asesor"}]
                            ]
                          }
                        }
                        """))
                .andRespond(withSuccess("{\"ok\":true}", MediaType.APPLICATION_JSON));

        assertTrue(client.sendWelcome(42, "Bienvenida").ok());
        server.verify();
    }

    @Test
    void answersCallbackQuery() {
        server.expect(requestTo(
                        "https://api.telegram.org/bot123:test/answerCallbackQuery"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {"callback_query_id":"cb-1","text":"Respuesta"}
                        """))
                .andRespond(withSuccess("{\"ok\":true}", MediaType.APPLICATION_JSON));

        assertTrue(client.answerCallbackQuery("cb-1", "Respuesta").ok());
        server.verify();
    }

    @Test
    void registersCommands() {
        server.expect(requestTo(
                        "https://api.telegram.org/bot123:test/setMyCommands"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {"commands":[{"command":"start","description":"Iniciar"}]}
                        """))
                .andRespond(withSuccess("{\"ok\":true}", MediaType.APPLICATION_JSON));

        assertTrue(client.setMyCommands(
                java.util.List.of(java.util.Map.of(
                        "command", "start", "description", "Iniciar"))).ok());
        server.verify();
    }

    @Test
    void registersWebhookWithSecretAndAllowedUpdates() {
        server.expect(requestTo(
                        "https://api.telegram.org/bot123:test/setWebhook"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {
                          "url": "https://example.ngrok.app/api/v1/telegram/webhook",
                          "secret_token": "webhook-secret",
                          "allowed_updates": ["message"]
                        }
                        """))
                .andRespond(withSuccess("{\"ok\":true}", MediaType.APPLICATION_JSON));

        assertTrue(client.setWebhook(
                "https://example.ngrok.app/api/v1/telegram/webhook",
                "webhook-secret",
                java.util.List.of("message")).ok());
        server.verify();
    }

    @Test
    void readsRetryAfterFromTelegramParameters() {
        server.expect(requestTo(
                        "https://api.telegram.org/bot123:test/sendMessage"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {
                          "ok": false,
                          "error_code": 429,
                          "description": "Too Many Requests",
                          "parameters": {"retry_after": 7}
                        }
                        """, MediaType.APPLICATION_JSON));

        TelegramApiResponse response = client.sendMessage(42, "Hola");

        assertEquals(429, response.errorCode());
        assertEquals(7, response.parameters().retryAfter());
        server.verify();
    }

    @Test
    void sendsBusinessWelcomeWithKeyboard() {
        server.expect(requestTo(
                        "https://api.telegram.org/bot123:test/sendMessage"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {
                          "business_connection_id": "business-1",
                          "chat_id": 42,
                          "text": "Bienvenida",
                          "reply_markup": {
                            "inline_keyboard": [
                              [{"text": "Tengo una consulta",
                                "callback_data": "menu:consulta"}],
                              [{"text": "Quiero hablar con el asesor",
                                "callback_data": "menu:asesor"}]
                            ]
                          }
                        }
                        """))
                .andRespond(withSuccess("{\"ok\":true}", MediaType.APPLICATION_JSON));

        assertTrue(client.sendBusinessWelcome("business-1", 42, "Bienvenida").ok());
        server.verify();
    }

    @Test
    void readsBusinessMessage() {
        server.expect(requestTo(
                        "https://api.telegram.org/bot123:test/readBusinessMessage"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {"business_connection_id":"business-1","chat_id":42,"message_id":77}
                        """))
                .andRespond(withSuccess("{\"ok\":true}", MediaType.APPLICATION_JSON));

        assertTrue(client.readBusinessMessage("business-1", 42, 77).ok());
        server.verify();
    }

    @Test
    void sendsBusinessMessageWithConnectionId() {
        server.expect(requestTo(
                        "https://api.telegram.org/bot123:test/sendMessage"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {"business_connection_id":"business-1","chat_id":42,"text":"Hola"}
                        """))
                .andRespond(withSuccess("{\"ok\":true}", MediaType.APPLICATION_JSON));

        assertTrue(client.sendBusinessMessage("business-1", 42, "Hola").ok());
        server.verify();
    }

    @Test
    void fetchesBusinessConnection() {
        server.expect(requestTo(
                        "https://api.telegram.org/bot123:test/getBusinessConnection"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {"business_connection_id":"business-1"}
                        """))
                .andRespond(withSuccess("""
                        {
                          "ok": true,
                          "result": {
                            "id": "business-1",
                            "user": {"id": 555, "username": "asesor"},
                            "user_chat_id": 666,
                            "is_enabled": true,
                            "can_reply": true
                          }
                        }
                        """, MediaType.APPLICATION_JSON));

        TelegramBusinessConnection connection =
                client.getBusinessConnection("business-1");

        assertEquals("business-1", connection.id());
        assertEquals(555L, connection.user().id());
        assertTrue(connection.enabled());
        assertTrue(connection.canReply());
        server.verify();
    }

    @Test
    void sendsDocumentMedia() throws Exception {
        Path file = Files.createTempFile("media", ".pdf");
        Files.writeString(file, "pdf");
        server.expect(requestTo(
                        "https://api.telegram.org/bot123:test/sendDocument"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.MULTIPART_FORM_DATA))
                .andExpect(content().string(containsString("factura.pdf")))
                .andRespond(withSuccess("{\"ok\":true}", MediaType.APPLICATION_JSON));

        assertTrue(client.sendMedia(
                MediaKind.DOCUMENT, 42, null, file, "factura.pdf", "Hola").ok());
        server.verify();
    }

    @Test
    void fetchesFileMetadata() {
        server.expect(requestTo("https://api.telegram.org/bot123:test/getFile"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {"file_id":"file-1"}
                        """))
                .andRespond(withSuccess("""
                        {"ok":true,"result":{"file_id":"file-1","file_unique_id":"u-1",
                         "file_size":12,"file_path":"media/file.pdf"}}
                        """, MediaType.APPLICATION_JSON));

        TelegramFile file = client.getFile("file-1");

        assertEquals("media/file.pdf", file.filePath());
        assertEquals(12L, file.fileSize());
        server.verify();
    }

    @Test
    void downloadsAFileStream() throws Exception {
        HttpServer fileServer = HttpServer.create(new InetSocketAddress(0), 0);
        byte[] content = "contenido".getBytes(StandardCharsets.UTF_8);
        fileServer.createContext("/file/bot123:test/media/file.pdf", exchange -> {
            exchange.sendResponseHeaders(200, content.length);
            exchange.getResponseBody().write(content);
            exchange.close();
        });
        fileServer.start();
        try {
            TelegramProperties properties = new TelegramProperties(
                    "123:test", "", "http://localhost:" + fileServer.getAddress().getPort(),
                    "", "", "", 5, 1000, 60000, 1000, 1000);
            TelegramBotApiClient downloadClient =
                    new TelegramBotApiClient(properties, RestClient.builder());

            try (InputStream stream =
                    downloadClient.downloadFile("media/file.pdf").getInputStream()) {
                assertArrayEquals(content, stream.readAllBytes());
            }
        } finally {
            fileServer.stop(0);
        }
    }

    @Test
    void timesOutWhenTelegramDoesNotRespond() throws Exception {
        try (ServerSocket serverSocket = new ServerSocket(0)) {
            Thread acceptor = new Thread(() -> {
                try (Socket ignored = serverSocket.accept()) {
                    Thread.sleep(1000);
                } catch (Exception ignored) {
                    Thread.currentThread().interrupt();
                }
            });
            acceptor.setDaemon(true);
            acceptor.start();

            TelegramProperties properties = new TelegramProperties(
                    "123:test", "", "http://localhost:" + serverSocket.getLocalPort(),
                    "", "", "", 5, 1000, 60000, 1000, 200);
            TelegramBotApiClient slowClient =
                    new TelegramBotApiClient(properties, RestClient.builder());

            assertThatThrownBy(() -> slowClient.sendMessage(42, "Hola"))
                    .isInstanceOf(ResourceAccessException.class);
        }
    }
}
