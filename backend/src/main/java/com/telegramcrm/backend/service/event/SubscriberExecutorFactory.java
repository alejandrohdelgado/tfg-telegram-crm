package com.telegramcrm.backend.service.event;

import java.util.concurrent.Executor;

/**
 * Crea el ejecutor de un suscriptor. En producción es un hilo por conexión;
 * en pruebas puede ser un ejecutor síncrono o manual.
 */
public interface SubscriberExecutorFactory {

    Executor create();

    void shutdown(Executor executor);
}
