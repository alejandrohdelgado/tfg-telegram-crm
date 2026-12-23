package com.telegramcrm.backend.exception;

public class MediaTooLargeException extends RuntimeException {

    public MediaTooLargeException() {
        super("El archivo supera el límite permitido");
    }
}
