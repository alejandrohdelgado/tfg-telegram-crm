package com.telegramcrm.backend.service.event;

import com.telegramcrm.backend.config.SseProperties;
import jakarta.annotation.PreDestroy;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Registro de conexiones SSE y difusión de eventos. Cada suscriptor tiene su
 * propio hilo y su propia cola; si uno se cierra o se llena, solo se elimina
 * esa conexión y se libera su ejecutor.
 */
@Component
public class ConversationEventBroadcaster {

    private final Set<SseSubscriber> subscribers = new CopyOnWriteArraySet<>();
    private final SubscriberExecutorFactory executorFactory;
    private final SseProperties properties;

    public ConversationEventBroadcaster(
            SubscriberExecutorFactory executorFactory, SseProperties properties) {
        this.executorFactory = executorFactory;
        this.properties = properties;
    }

    public SseSubscriber register(SseEmitter emitter) {
        AtomicReference<SseSubscriber> reference = new AtomicReference<>();
        SseSubscriber subscriber = new SseSubscriber(
                emitter,
                properties.queueCapacity(),
                properties.retryMs(),
                executorFactory.create(),
                () -> unregister(reference.get()));
        reference.set(subscriber);
        // Alta antes de los callbacks: si la conexión se completa en esta ventana,
        // unregister encuentra al suscriptor y libera su ejecutor.
        subscribers.add(subscriber);
        emitter.onCompletion(subscriber::close);
        emitter.onTimeout(subscriber::close);
        emitter.onError(error -> subscriber.close());
        return subscriber;
    }

    public void broadcast(String eventName, Object payload) {
        for (SseSubscriber subscriber : subscribers) {
            if (subscriber.isClosed()) {
                unregister(subscriber);
                continue;
            }
            subscriber.enqueue(eventName, payload);
        }
    }

    public void unregister(SseSubscriber subscriber) {
        if (subscriber == null) {
            return;
        }
        if (subscribers.remove(subscriber)) {
            executorFactory.shutdown(subscriber.executor());
        }
    }

    public int subscriberCount() {
        return subscribers.size();
    }

    /**
     * Mantiene viva cada conexión con un comentario SSE. Un fallo de envío
     * cierra solo al suscriptor afectado.
     */
    @Scheduled(fixedDelayString = "${app.sse.heartbeat-interval-ms:15000}")
    public void heartbeat() {
        for (SseSubscriber subscriber : subscribers) {
            if (subscriber.isClosed()) {
                unregister(subscriber);
                continue;
            }
            subscriber.heartbeat();
        }
    }

    @PreDestroy
    void closeAll() {
        for (SseSubscriber subscriber : subscribers) {
            subscriber.close();
        }
    }
}
