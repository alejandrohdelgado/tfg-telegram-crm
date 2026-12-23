package com.telegramcrm.backend.web.sse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.telegramcrm.backend.config.SseProperties;
import com.telegramcrm.backend.exception.SnapshotUnavailableException;
import com.telegramcrm.backend.service.ClientService;
import com.telegramcrm.backend.domain.ConversationChannel;
import com.telegramcrm.backend.service.ClientSummary;
import com.telegramcrm.backend.service.event.ConversationEventBroadcaster;
import com.telegramcrm.backend.service.event.SseEventNames;
import com.telegramcrm.backend.service.event.SubscriberExecutorFactory;
import com.telegramcrm.backend.web.dto.ClientSummaryResponse;
import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executor;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

class ConversationStreamServiceTest {

    private static final SseProperties PROPERTIES = new SseProperties(5000, 10, 15000, 0);

    @Test
    void sendsSnapshotAsFirstEventAndRegistersSubscriber() {
        ClientService clientService = mock(ClientService.class);
        when(clientService.listSummaries()).thenReturn(List.of(summary("Ana")));
        FakeExecutorFactory factory = new FakeExecutorFactory();
        ConversationStreamService service = new ConversationStreamService(
                clientService, new ConversationEventBroadcaster(factory, PROPERTIES));
        RecordingSseEmitter emitter = new RecordingSseEmitter();

        SseEmitter returned = service.open(emitter);
        factory.runAll();

        assertThat(returned).isSameAs(emitter);
        assertThat(emitter.sent()).hasSize(1);
        assertThat(snapshotOf(emitter)).extracting(ClientSummaryResponse::name)
                .containsExactly("Ana");
    }

    @Test
    void eventsDuringSnapshotStayQueuedBehindIt() {
        ClientService clientService = mock(ClientService.class);
        FakeExecutorFactory factory = new FakeExecutorFactory();
        ConversationEventBroadcaster broadcaster =
                new ConversationEventBroadcaster(factory, PROPERTIES);
        ConversationStreamService service = new ConversationStreamService(clientService, broadcaster);
        RecordingSseEmitter emitter = new RecordingSseEmitter();
        when(clientService.listSummaries()).thenAnswer(invocation -> {
            broadcaster.broadcast(SseEventNames.MESSAGE_CREATED, List.of("evento"));
            return List.of(summary("Ana"));
        });

        service.open(emitter);
        factory.runAll();

        assertThat(emitter.sent()).hasSize(2);
        assertThat(snapshotOf(emitter)).extracting(ClientSummaryResponse::name)
                .containsExactly("Ana");
        assertThat(emitter.sent().get(1)).isEqualTo(List.of("evento"));
    }

    @Test
    void failedSnapshotUnregistersSubscriberAndReleasesExecutor() {
        ClientService clientService = mock(ClientService.class);
        when(clientService.listSummaries()).thenThrow(new IllegalStateException("base de datos caída"));
        FakeExecutorFactory factory = new FakeExecutorFactory();
        ConversationEventBroadcaster broadcaster =
                new ConversationEventBroadcaster(factory, PROPERTIES);
        ConversationStreamService service = new ConversationStreamService(clientService, broadcaster);
        RecordingSseEmitter emitter = new RecordingSseEmitter();

        assertThatThrownBy(() -> service.open(emitter))
                .isInstanceOf(SnapshotUnavailableException.class);

        assertThat(broadcaster.subscriberCount()).isZero();
        assertThat(factory.shutdowns()).isEqualTo(1);
        assertThat(emitter.sent()).isEmpty();
    }

    private static ClientSummary summary(String name) {
        return new ClientSummary(UUID.randomUUID(), name, 42L, 0,
                OffsetDateTime.now(), ConversationChannel.BOT, true, null, null);
    }

    @SuppressWarnings("unchecked")
    private static List<ClientSummaryResponse> snapshotOf(RecordingSseEmitter emitter) {
        return (List<ClientSummaryResponse>) emitter.sent().get(0);
    }

    private static final class FakeExecutorFactory implements SubscriberExecutorFactory {

        private final List<ManualExecutor> executors = new ArrayList<>();
        private int shutdowns;

        @Override
        public Executor create() {
            ManualExecutor executor = new ManualExecutor();
            executors.add(executor);
            return executor;
        }

        @Override
        public void shutdown(Executor executor) {
            shutdowns++;
        }

        void runAll() {
            boolean progressed = true;
            while (progressed) {
                progressed = false;
                for (ManualExecutor executor : executors) {
                    progressed |= executor.runAll();
                }
            }
        }

        int shutdowns() {
            return shutdowns;
        }
    }

    private static final class ManualExecutor implements Executor {

        private final List<Runnable> tasks = new ArrayList<>();

        @Override
        public void execute(Runnable command) {
            tasks.add(command);
        }

        boolean runAll() {
            boolean ran = false;
            while (!tasks.isEmpty()) {
                tasks.remove(0).run();
                ran = true;
            }
            return ran;
        }
    }

    private static final class RecordingSseEmitter extends SseEmitter {

        private final List<Object> sent = new ArrayList<>();

        @Override
        public void send(SseEventBuilder builder) throws IOException {
            builder.build().stream()
                    .filter(data -> !(data.getData() instanceof String))
                    .forEach(data -> sent.add(data.getData()));
        }

        List<Object> sent() {
            return sent;
        }
    }
}
