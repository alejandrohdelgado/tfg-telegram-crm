package com.telegramcrm.backend.exception;

/**
 * El snapshot inicial del panel no se pudo construir. La respuesta HTTP es un
 * 503 genérico: el detalle interno se registra en el servidor, no se expone.
 */
public class SnapshotUnavailableException extends RuntimeException {

    public SnapshotUnavailableException(String message) {
        super(message);
    }

    public SnapshotUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
