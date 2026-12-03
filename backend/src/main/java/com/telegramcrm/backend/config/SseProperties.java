package com.telegramcrm.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Parámetros del stream SSE. Los valores por defecto se aplican si falta la
 * propiedad para que un despliegue mínimo no necesite configuración extra.
 */
@ConfigurationProperties(prefix = "app.sse")
public record SseProperties(
        long retryMs,
        int queueCapacity,
        long heartbeatIntervalMs,
        long emitterTimeoutMs) {

    public SseProperties {
        if (retryMs <= 0) {
            retryMs = 5000;
        }
        if (queueCapacity <= 0) {
            queueCapacity = 100;
        }
        if (heartbeatIntervalMs <= 0) {
            heartbeatIntervalMs = 15000;
        }
        if (emitterTimeoutMs < 0) {
            emitterTimeoutMs = 0;
        }
    }
}
