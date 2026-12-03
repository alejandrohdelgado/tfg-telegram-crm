package com.telegramcrm.backend.service.event;

import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.stereotype.Component;

/**
 * Un hilo por suscriptor: un panel lento solo bloquea su propia conexión.
 */
@Component
public class SingleThreadSubscriberExecutorFactory implements SubscriberExecutorFactory {

    @Override
    public Executor create() {
        return Executors.newSingleThreadExecutor();
    }

    @Override
    public void shutdown(Executor executor) {
        if (executor instanceof ExecutorService service) {
            service.shutdownNow();
        }
    }
}
