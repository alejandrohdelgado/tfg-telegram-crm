package com.telegramcrm.backend.web.dto;

/**
 * Estado del servicio. Nunca incluye detalles del fallo.
 */
public record HealthResponse(String status) {

    public static final String UP = "UP";
    public static final String DOWN = "DOWN";

    public static HealthResponse up() {
        return new HealthResponse(UP);
    }

    public static HealthResponse down() {
        return new HealthResponse(DOWN);
    }
}
