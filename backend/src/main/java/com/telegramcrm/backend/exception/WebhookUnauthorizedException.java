package com.telegramcrm.backend.exception;

public class WebhookUnauthorizedException extends RuntimeException {

    public WebhookUnauthorizedException() {
        super("El secreto del webhook no es válido");
    }
}
