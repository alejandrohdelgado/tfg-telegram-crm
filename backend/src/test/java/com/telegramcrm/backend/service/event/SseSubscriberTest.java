package com.telegramcrm.backend.service.event;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

class SseSubscriberTest {

    @Test
    void sendsSnapshotBeforeEventsBufferedDuringSnapshot() {
        ManualExecutor executor = new ManualExecutor();
        RecordingSseEmitter emitter = new RecordingSseEmitter();
        AtomicInteger closedCount = new AtomicInteger();
        SseSubscriber subscriber = new SseSubscriber(
                emitter, 10, 5000, executor, closedCount::incrementAndGet);

        subscriber.enqueue("message.created", List.of("evento"));
        subscriber.start(List.of("snapshot"));
        executor.runAll();

        assertThat(emitter.sent()).containsExactly(List.of("snapshot"), List.of("evento"));
        assertThat(closedCount).hasValue(0);
    }

    @Test
    void sendsEventsInOrder() {
        ManualExecutor executor = new ManualExecutor();
        RecordingSseEmitter emitter = new RecordingSseEmitter();
        SseSubscriber subscriber = new SseSubscriber(
                emitter, 10, 5000, executor, () -> {
                });

        subscriber.start(List.of("snapshot"));
        executor.runAll();
        subscriber.enqueue("message.created", List.of("uno"));
        subscriber.enqueue("message.read", List.of("dos"));
        executor.runAll();

        assertThat(emitter.sent())
                .containsExactly(List.of("snapshot"), List.of("uno"), List.of("dos"));
    }

    @Test
    void closesSubscriberWhenQueueIsFull() {
        ManualExecutor executor = new ManualExecutor();
        RecordingSseEmitter emitter = new RecordingSseEmitter();
        AtomicInteger closedCount = new AtomicInteger();
        SseSubscriber subscriber = new SseSubscriber(
                emitter, 2, 5000, executor, closedCount::incrementAndGet);

        subscriber.start(List.of("snapshot"));
        subscriber.enqueue("message.created", List.of("uno"));
        subscriber.enqueue("message.created", List.of("dos"));

        assertThat(subscriber.isClosed()).isTrue();
        assertThat(closedCount).hasValue(1);
        assertThat(emitter.sent()).isEmpty();
    }

    @Test
    void snapshotAndBufferedEventRespectCapacity() {
        ManualExecutor executor = new ManualExecutor();
        RecordingSseEmitter emitter = new RecordingSseEmitter();
        SseSubscriber subscriber = new SseSubscriber(
                emitter, 2, 5000, executor, () -> {
                });

        subscriber.enqueue("message.created", List.of("evento"));
        subscriber.start(List.of("snapshot"));
        executor.runAll();

        assertThat(subscriber.isClosed()).isFalse();
        assertThat(emitter.sent()).containsExactly(List.of("snapshot"), List.of("evento"));
    }

    @Test
    void closeNotifiesOnlyOnceAndIgnoresLaterEvents() {
        ManualExecutor executor = new ManualExecutor();
        RecordingSseEmitter emitter = new RecordingSseEmitter();
        AtomicInteger closedCount = new AtomicInteger();
        SseSubscriber subscriber = new SseSubscriber(
                emitter, 10, 5000, executor, closedCount::incrementAndGet);

        subscriber.start(List.of("snapshot"));
        subscriber.close();
        subscriber.close();
        subscriber.enqueue("message.created", List.of("tarde"));
        executor.runAll();

        assertThat(subscriber.isClosed()).isTrue();
        assertThat(closedCount).hasValue(1);
        assertThat(emitter.sent()).isEmpty();
    }

    @Test
    void heartbeatSendsCommentWithoutGeneratingEvent() {
        ManualExecutor executor = new ManualExecutor();
        RecordingSseEmitter emitter = new RecordingSseEmitter();
        SseSubscriber subscriber = new SseSubscriber(
                emitter, 10, 5000, executor, () -> {
                });

        subscriber.start(List.of("snapshot"));
        executor.runAll();
        subscriber.heartbeat();
        executor.runAll();

        assertThat(emitter.hasComment("keep-alive")).isTrue();
        assertThat(emitter.sent()).containsExactly(List.of("snapshot"));
        assertThat(subscriber.isClosed()).isFalse();
    }

    @Test
    void heartbeatIsDroppedWhenQueueIsFull() {
        ManualExecutor executor = new ManualExecutor();
        RecordingSseEmitter emitter = new RecordingSseEmitter();
        SseSubscriber subscriber = new SseSubscriber(
                emitter, 1, 5000, executor, () -> {
                });

        subscriber.start(List.of("snapshot"));
        subscriber.heartbeat();
        executor.runAll();

        assertThat(subscriber.isClosed()).isFalse();
        assertThat(emitter.hasComment("keep-alive")).isFalse();
        assertThat(emitter.sent()).containsExactly(List.of("snapshot"));
    }

    private static final class ManualExecutor implements Executor {

        private final List<Runnable> tasks = new ArrayList<>();

        @Override
        public void execute(Runnable command) {
            tasks.add(command);
        }

        void runAll() {
            while (!tasks.isEmpty()) {
                tasks.remove(0).run();
            }
        }
    }

    private static final class RecordingSseEmitter extends SseEmitter {

        private final List<Object> sent = new ArrayList<>();
        private final List<String> rawText = new ArrayList<>();

        @Override
        public void send(SseEventBuilder builder) throws IOException {
            builder.build().forEach(data -> {
                if (data.getData() instanceof String text) {
                    rawText.add(text);
                } else {
                    sent.add(data.getData());
                }
            });
        }

        boolean hasComment(String text) {
            return rawText.stream().anyMatch(raw -> raw.contains(text));
        }

        List<Object> sent() {
            return sent;
        }
    }
}
