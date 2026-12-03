package com.telegramcrm.backend.service.event;

import static org.assertj.core.api.Assertions.assertThat;

import com.telegramcrm.backend.config.SseProperties;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

class ConversationEventBroadcasterTest {

    private static final SseProperties PROPERTIES = new SseProperties(5000, 10, 15000, 0);

    @Test
    void allSubscribersReceiveTheSameEvents() {
        FakeExecutorFactory factory = new FakeExecutorFactory();
        ConversationEventBroadcaster broadcaster = new ConversationEventBroadcaster(factory, PROPERTIES);
        RecordingSseEmitter firstEmitter = new RecordingSseEmitter();
        RecordingSseEmitter secondEmitter = new RecordingSseEmitter();

        SseSubscriber first = broadcaster.register(firstEmitter);
        SseSubscriber second = broadcaster.register(secondEmitter);
        first.start(List.of("snapshot"));
        second.start(List.of("snapshot"));
        factory.runAll();
        broadcaster.broadcast(SseEventNames.MESSAGE_CREATED, List.of("mensaje"));

        factory.runAll();

        assertThat(firstEmitter.sent()).containsExactly(List.of("snapshot"), List.of("mensaje"));
        assertThat(secondEmitter.sent()).containsExactly(List.of("snapshot"), List.of("mensaje"));
        assertThat(broadcaster.subscriberCount()).isEqualTo(2);
    }

    @Test
    void slowSubscriberIsClosedWithoutAffectingTheOthers() {
        FakeExecutorFactory factory = new FakeExecutorFactory();
        ConversationEventBroadcaster broadcaster =
                new ConversationEventBroadcaster(factory, new SseProperties(5000, 1, 15000, 0));
        RecordingSseEmitter slowEmitter = new RecordingSseEmitter();
        RecordingSseEmitter healthyEmitter = new RecordingSseEmitter();

        SseSubscriber slow = broadcaster.register(slowEmitter);
        SseSubscriber healthy = broadcaster.register(healthyEmitter);
        slow.start(List.of("snapshot"));
        healthy.start(List.of("snapshot"));
        factory.runAll();

        broadcaster.broadcast(SseEventNames.MESSAGE_CREATED, List.of("uno"));
        factory.runPendingFor(1);
        broadcaster.broadcast(SseEventNames.MESSAGE_CREATED, List.of("dos"));
        factory.runPendingFor(1);

        assertThat(slow.isClosed()).isTrue();
        assertThat(slowEmitter.sent()).containsExactly(List.of("snapshot"));
        assertThat(healthyEmitter.sent()).containsExactly(List.of("snapshot"), List.of("uno"), List.of("dos"));
        assertThat(broadcaster.subscriberCount()).isEqualTo(1);
        assertThat(factory.shutdowns()).isEqualTo(1);
    }

    @Test
    void closedSubscriberIsRemovedAndExecutorReleasedOnlyOnce() {
        FakeExecutorFactory factory = new FakeExecutorFactory();
        ConversationEventBroadcaster broadcaster = new ConversationEventBroadcaster(factory, PROPERTIES);
        RecordingSseEmitter emitter = new RecordingSseEmitter();

        SseSubscriber subscriber = broadcaster.register(emitter);
        broadcaster.broadcast(SseEventNames.MESSAGE_READ, List.of("evento"));
        broadcaster.unregister(subscriber);
        broadcaster.unregister(subscriber);
        broadcaster.broadcast(SseEventNames.MESSAGE_READ, List.of("otro"));
        factory.runAll();

        assertThat(broadcaster.subscriberCount()).isZero();
        assertThat(factory.shutdowns()).isEqualTo(1);
        assertThat(emitter.sent()).isEmpty();
    }

    @Test
    void failedSendClosesOnlyThatSubscriber() {
        FakeExecutorFactory factory = new FakeExecutorFactory();
        ConversationEventBroadcaster broadcaster = new ConversationEventBroadcaster(factory, PROPERTIES);
        RecordingSseEmitter failingEmitter = new RecordingSseEmitter();
        RecordingSseEmitter healthyEmitter = new RecordingSseEmitter();
        failingEmitter.failOnSend();

        SseSubscriber failing = broadcaster.register(failingEmitter);
        SseSubscriber healthy = broadcaster.register(healthyEmitter);
        failing.start(List.of("snapshot"));
        healthy.start(List.of("snapshot"));
        factory.runAll();
        broadcaster.broadcast(SseEventNames.MESSAGE_CREATED, List.of("mensaje"));
        factory.runAll();

        assertThat(failing.isClosed()).isTrue();
        assertThat(healthy.isClosed()).isFalse();
        assertThat(healthyEmitter.sent()).containsExactly(List.of("snapshot"), List.of("mensaje"));
        assertThat(broadcaster.subscriberCount()).isEqualTo(1);
    }

    @Test
    void heartbeatReachesAllSubscribersAsCommentOnly() {
        FakeExecutorFactory factory = new FakeExecutorFactory();
        ConversationEventBroadcaster broadcaster = new ConversationEventBroadcaster(factory, PROPERTIES);
        RecordingSseEmitter firstEmitter = new RecordingSseEmitter();
        RecordingSseEmitter secondEmitter = new RecordingSseEmitter();

        SseSubscriber first = broadcaster.register(firstEmitter);
        SseSubscriber second = broadcaster.register(secondEmitter);
        first.start(List.of("snapshot"));
        second.start(List.of("snapshot"));
        factory.runAll();

        broadcaster.heartbeat();
        factory.runAll();

        assertThat(firstEmitter.hasComment("keep-alive")).isTrue();
        assertThat(secondEmitter.hasComment("keep-alive")).isTrue();
        assertThat(firstEmitter.sent()).containsExactly(List.of("snapshot"));
        assertThat(secondEmitter.sent()).containsExactly(List.of("snapshot"));
        assertThat(first.isClosed()).isFalse();
        assertThat(second.isClosed()).isFalse();
    }

    @Test
    void completionCallbackUnregistersAndReleasesExecutor() {
        FakeExecutorFactory factory = new FakeExecutorFactory();
        ConversationEventBroadcaster broadcaster = new ConversationEventBroadcaster(factory, PROPERTIES);
        RecordingSseEmitter emitter = new RecordingSseEmitter();

        SseSubscriber subscriber = broadcaster.register(emitter);
        emitter.completeNow();

        assertThat(subscriber.isClosed()).isTrue();
        assertThat(broadcaster.subscriberCount()).isZero();
        assertThat(factory.shutdowns()).isEqualTo(1);
    }

    @Test
    void timeoutCallbackUnregistersAndReleasesExecutor() {
        FakeExecutorFactory factory = new FakeExecutorFactory();
        ConversationEventBroadcaster broadcaster = new ConversationEventBroadcaster(factory, PROPERTIES);
        RecordingSseEmitter emitter = new RecordingSseEmitter();

        SseSubscriber subscriber = broadcaster.register(emitter);
        emitter.timeoutNow();

        assertThat(subscriber.isClosed()).isTrue();
        assertThat(broadcaster.subscriberCount()).isZero();
        assertThat(factory.shutdowns()).isEqualTo(1);
    }

    @Test
    void errorCallbackUnregistersAndReleasesExecutor() {
        FakeExecutorFactory factory = new FakeExecutorFactory();
        ConversationEventBroadcaster broadcaster = new ConversationEventBroadcaster(factory, PROPERTIES);
        RecordingSseEmitter emitter = new RecordingSseEmitter();

        SseSubscriber subscriber = broadcaster.register(emitter);
        emitter.errorNow();

        assertThat(subscriber.isClosed()).isTrue();
        assertThat(broadcaster.subscriberCount()).isZero();
        assertThat(factory.shutdowns()).isEqualTo(1);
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

        void runPendingFor(int index) {
            executors.get(index).runPending();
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

        void runPending() {
            if (!tasks.isEmpty()) {
                tasks.remove(0).run();
            }
        }
    }

    private static final class RecordingSseEmitter extends SseEmitter {

        private final List<Object> sent = new ArrayList<>();
        private final List<String> rawText = new ArrayList<>();
        private boolean failOnSend;
        private Runnable completion;
        private Runnable timeout;
        private Consumer<Throwable> error;

        @Override
        public void send(SseEventBuilder builder) throws IOException {
            if (failOnSend) {
                throw new IOException("conexión cerrada");
            }
            builder.build().forEach(data -> {
                if (data.getData() instanceof String text) {
                    rawText.add(text);
                } else {
                    sent.add(data.getData());
                }
            });
        }

        @Override
        public void onCompletion(Runnable callback) {
            this.completion = callback;
        }

        @Override
        public void onTimeout(Runnable callback) {
            this.timeout = callback;
        }

        @Override
        public void onError(Consumer<Throwable> callback) {
            this.error = callback;
        }

        @Override
        public void complete() {
            // El contenedor real cierra la conexión; aquí no hay handler.
        }

        @Override
        public void completeWithError(Throwable throwable) {
            // El contenedor real cierra la conexión; aquí no hay handler.
        }

        void completeNow() {
            completion.run();
        }

        void timeoutNow() {
            timeout.run();
        }

        void errorNow() {
            error.accept(new IOException("conexión perdida"));
        }

        boolean hasComment(String text) {
            return rawText.stream().anyMatch(raw -> raw.contains(text));
        }

        void failOnSend() {
            failOnSend = true;
        }

        List<Object> sent() {
            return sent;
        }
    }
}
