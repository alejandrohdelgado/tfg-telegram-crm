package com.telegramcrm.backend.exception;

public class MediaTypeNotAllowedException extends RuntimeException {

    public MediaTypeNotAllowedException() {
        super("El tipo de archivo no está permitido");
    }
}
