package com.telegramcrm.backend.exception;

public class BusinessReplyNotAllowedException extends IllegalStateException {

    public BusinessReplyNotAllowedException(String reason) {
        super("No se puede responder: " + reason);
    }
}
