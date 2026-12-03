package com.telegramcrm.backend.web.sse;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.repository.ClientRepository;
import com.telegramcrm.backend.repository.MessageRepository;
import com.telegramcrm.backend.service.ClientService;
import com.telegramcrm.backend.service.MessageService;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SseIntegrationTest {

    private static final Duration EVENT_TIMEOUT = Duration.ofSeconds(10);
    private static final long NO_EVENT_WAIT_MS = 700;

    @LocalServerPort
    private int port;

    @Autowired
    private ClientService clientService;

    @Autowired
    private MessageService messageService;

    @Autowired
    private ClientRepository clientRepository;

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private final List<SseClient> connections = new ArrayList<>();
    private Client client;

    @BeforeEach
    void createClient() {
        long chatId = Math.abs(System.nanoTime());
        client = clientService.createClient(chatId, "Cliente SSE de integración");
    }

    @AfterEach
    void cleanup() {
        connections.forEach(SseClient::close);
        connections.clear();
        messageRepository.deleteAll(
                messageRepository.findByClientIdOrderByCreatedAtAscIdAsc(client.getId()));
        clientRepository.deleteById(client.getId());
    }

    @Test
    void snapshotAndMessageEventsReachTwoTabs() throws Exception {
        SseClient firstTab = connect();
        SseClient secondTab = connect();

        assertSnapshotContains(firstTab.next(), client.getId());
        assertSnapshotContains(secondTab.next(), client.getId());

        Message created = messageService.recordClientMessage(client.getId(), "Hola desde el cliente");

        JsonNode createdPayload = assertCreated(firstTab.next(), created.getId());
        assertThat(createdPayload.path("message").path("content").asText())
                .isEqualTo("Hola desde el cliente");
        assertCreated(secondTab.next(), created.getId());

        messageService.markReadByAdvisor(created.getId());

        assertRead(firstTab.next(), created.getId());
        assertRead(secondTab.next(), created.getId());
    }

    @Test
    void secondReadDoesNotEmitAnotherEvent() throws Exception {
        SseClient tab = connect();
        assertSnapshotContains(tab.next(), client.getId());

        Message created = messageService.recordClientMessage(client.getId(), "Mensaje único");
        assertCreated(tab.next(), created.getId());

        messageService.markReadByAdvisor(created.getId());
        assertRead(tab.next(), created.getId());

        messageService.markReadByAdvisor(created.getId());

        assertThat(tab.poll(NO_EVENT_WAIT_MS))
                .as("una segunda lectura no debe emitir message.read")
                .isNull();
    }

    private SseClient connect() throws Exception {
        URI uri = URI.create("http://localhost:" + port + "/api/v1/events");
        SseClient sseClient = new SseClient(uri, objectMapper);
        connections.add(sseClient);
        return sseClient;
    }

    private void assertSnapshotContains(SseFrame frame, UUID clientId) throws IOException {
        assertThat(frame.name()).isEqualTo("snapshot");
        JsonNode snapshot = objectMapper.readTree(frame.data());
        assertThat(snapshot.isArray()).isTrue();
        assertThat(snapshot.findValuesAsText("id")).contains(clientId.toString());
    }

    private JsonNode assertCreated(SseFrame frame, UUID messageId) throws IOException {
        assertThat(frame.name()).isEqualTo("message.created");
        return assertMessagePayload(frame, messageId);
    }

    private void assertRead(SseFrame frame, UUID messageId) throws IOException {
        assertThat(frame.name()).isEqualTo("message.read");
        JsonNode payload = assertMessagePayload(frame, messageId);
        assertThat(payload.path("client").path("unreadCount").asLong()).isZero();
    }

    private JsonNode assertMessagePayload(SseFrame frame, UUID messageId) throws IOException {
        JsonNode payload = objectMapper.readTree(frame.data());
        assertThat(payload.path("message").path("id").asText()).isEqualTo(messageId.toString());
        assertThat(payload.path("client").path("id").asText())
                .isEqualTo(client.getId().toString());
        return payload;
    }

    private record SseFrame(String name, String data) {
    }

    /**
     * Lector mínimo de SSE: acumula `event:` y `data:` hasta la línea en blanco.
     * Ignora `retry:` y los comentarios de latido.
     */
    private static final class SseClient implements AutoCloseable {

        private final BlockingQueue<SseFrame> frames = new LinkedBlockingQueue<>();
        private final ExecutorService reader = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "sse-test-reader");
            thread.setDaemon(true);
            return thread;
        });
        private final InputStream body;
        private final Future<?> readTask;

        SseClient(URI uri, ObjectMapper objectMapper) throws Exception {
            HttpClient http = HttpClient.newBuilder()
                    .connectTimeout(EVENT_TIMEOUT)
                    .build();
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .header("Accept", "text/event-stream")
                    .GET()
                    .build();
            HttpResponse<InputStream> response =
                    http.send(request, HttpResponse.BodyHandlers.ofInputStream());
            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.headers().firstValue("content-type").orElse(""))
                    .contains("text/event-stream")
                    .contains("charset=UTF-8");
            body = response.body();
            readTask = reader.submit(() -> readFrames(body));
        }

        private void readFrames(InputStream input) {
            try (BufferedReader lines = new BufferedReader(
                    new InputStreamReader(input, StandardCharsets.UTF_8))) {
                String eventName = null;
                StringBuilder data = new StringBuilder();
                String line;
                while ((line = lines.readLine()) != null) {
                    if (line.isEmpty()) {
                        if (eventName != null) {
                            frames.add(new SseFrame(eventName, data.toString()));
                        }
                        eventName = null;
                        data.setLength(0);
                    } else if (line.startsWith("event:")) {
                        eventName = line.substring("event:".length()).trim();
                    } else if (line.startsWith("data:")) {
                        if (!data.isEmpty()) {
                            data.append('\n');
                        }
                        data.append(line.substring("data:".length()).trim());
                    }
                }
            } catch (IOException ignored) {
                // La conexión se cierra al terminar el test.
            }
        }

        SseFrame next() throws InterruptedException {
            SseFrame frame = frames.poll(EVENT_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
            assertThat(frame).as("no llegó ningún evento SSE en " + EVENT_TIMEOUT).isNotNull();
            return frame;
        }

        SseFrame poll(long millis) throws InterruptedException {
            return frames.poll(millis, TimeUnit.MILLISECONDS);
        }

        @Override
        public void close() {
            readTask.cancel(true);
            try {
                body.close();
            } catch (IOException ignored) {
                // Cierre best-effort del stream de prueba.
            }
            reader.shutdownNow();
        }
    }
}
