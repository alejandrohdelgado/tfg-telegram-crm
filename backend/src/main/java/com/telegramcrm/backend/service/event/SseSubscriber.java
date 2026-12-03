package com.telegramcrm.backend.service.event;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Una conexión SSE con cola acotada. El snapshot se envía siempre antes de los
 * eventos que llegaron mientras se construía. El drenaje se hace en el ejecutor
 * del suscriptor para no bloquear a los demás paneles.
 */
public final class SseSubscriber {

    private final SseEmitter emitter;
    private final int capacity;
    private final long retryMs;
    private final Executor executor;
    private final Runnable onClosed;
    private final ArrayDeque<OutboundEvent> queue = new ArrayDeque<>();
    private final AtomicBoolean drainScheduled = new AtomicBoolean(false);

    private boolean ready;
    private boolean draining;
    private boolean closed;

    SseSubscriber(
            SseEmitter emitter,
            int capacity,
            long retryMs,
            Executor executor,
            Runnable onClosed) {
        if (capacity < 1) {
            throw new IllegalArgumentException("La capacidad de la cola debe ser mayor que cero");
        }
        this.emitter = emitter;
        this.capacity = capacity;
        this.retryMs = retryMs;
        this.executor = executor;
        this.onClosed = onClosed;
    }

    public void start(Object snapshot) {
        synchronized (this) {
            if (closed || ready) {
                return;
            }
            queue.addFirst(OutboundEvent.snapshot(snapshot));
            ready = true;
        }
        scheduleDrain();
    }

    void enqueue(String eventName, Object payload) {
        boolean overflow;
        synchronized (this) {
            if (closed) {
                return;
            }
            // Antes del snapshot se reserva una plaza para él, de modo que el
            // total (snapshot + eventos) nunca supere la capacidad.
            int limit = ready ? capacity : capacity - 1;
            overflow = queue.size() >= limit;
            if (!overflow) {
                queue.addLast(OutboundEvent.event(eventName, payload));
            }
        }
        if (overflow) {
            closeWithError();
            return;
        }
        synchronized (this) {
            if (!ready) {
                return;
            }
        }
        scheduleDrain();
    }

    /**
     * Encola un comentario SSE. El latido es prescindible: si la cola está
     * llena se descarta, nunca cierra la conexión.
     */
    void heartbeat() {
        synchronized (this) {
            if (closed || !ready || queue.size() >= capacity) {
                return;
            }
            queue.addLast(OutboundEvent.heartbeatEvent());
        }
        scheduleDrain();
    }

    void close() {
        closeInternal(false);
    }

    boolean isClosed() {
        synchronized (this) {
            return closed;
        }
    }

    Executor executor() {
        return executor;
    }

    private void scheduleDrain() {
        if (!drainScheduled.compareAndSet(false, true)) {
            return;
        }
        try {
            executor.execute(() -> {
                drainScheduled.set(false);
                drain();
            });
        } catch (RuntimeException ex) {
            drainScheduled.set(false);
            closeWithError();
        }
    }

    private void drain() {
        synchronized (this) {
            if (draining || closed) {
                return;
            }
            draining = true;
        }
        boolean reschedule = false;
        try {
            while (true) {
                OutboundEvent event;
                synchronized (this) {
                    if (closed) {
                        return;
                    }
                    event = queue.poll();
                    if (event == null) {
                        return;
                    }
                }
                send(event);
            }
        } catch (RuntimeException ex) {
            closeWithError();
        } finally {
            synchronized (this) {
                draining = false;
                reschedule = !closed && !queue.isEmpty();
            }
            if (reschedule) {
                scheduleDrain();
            }
        }
    }

    private void send(OutboundEvent event) {
        try {
            SseEmitter.SseEventBuilder builder;
            if (event.heartbeat()) {
                builder = SseEmitter.event().comment("keep-alive");
            } else {
                builder = SseEmitter.event()
                        .name(event.name())
                        .data(event.payload(), MediaType.APPLICATION_JSON);
                if (event.withRetry()) {
                    builder.reconnectTime(retryMs);
                }
            }
            emitter.send(builder);
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo enviar el evento SSE", ex);
        }
    }

    private void closeWithError() {
        closeInternal(true);
    }

    private void closeInternal(boolean error) {
        synchronized (this) {
            if (closed) {
                return;
            }
            closed = true;
            queue.clear();
        }
        try {
            if (error) {
                emitter.completeWithError(
                        new IllegalStateException("La conexión SSE se ha cerrado"));
            } else {
                emitter.complete();
            }
        } catch (RuntimeException ignored) {
            // El contenedor puede haber cerrado ya la conexión.
        }
        onClosed.run();
    }

    private record OutboundEvent(
            String name, Object payload, boolean withRetry, boolean heartbeat) {

        static OutboundEvent snapshot(Object snapshot) {
            return new OutboundEvent(SseEventNames.SNAPSHOT, snapshot, true, false);
        }

        static OutboundEvent event(String name, Object payload) {
            return new OutboundEvent(name, payload, false, false);
        }

        static OutboundEvent heartbeatEvent() {
            return new OutboundEvent(null, null, false, true);
        }
    }
}
