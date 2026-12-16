package com.telegramcrm.backend.service.event;

import com.telegramcrm.backend.service.TelegramSendService;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class AdvisorMessageSendListener {

    private final TelegramSendService sendService;

    public AdvisorMessageSendListener(TelegramSendService sendService) {
        this.sendService = sendService;
    }

    @Async("telegramTaskExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onMessageCreated(MessageCreatedEvent event) {
        sendService.sendIfAdvisor(event.messageId());
    }
}
