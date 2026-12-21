package com.telegramcrm.backend.service.event;

/**
 * Nombres estables de los eventos SSE del contrato.
 */
public final class SseEventNames {

    public static final String SNAPSHOT = "snapshot";
    public static final String MESSAGE_CREATED = "message.created";
    public static final String MESSAGE_READ = "message.read";
    public static final String MESSAGE_DELIVERY_CHANGED = "message.delivery_changed";
    public static final String BUSINESS_CONNECTION_CHANGED = "business.connection_changed";
    public static final String MESSAGE_DELETED = "message.deleted";

    private SseEventNames() {
    }
}
