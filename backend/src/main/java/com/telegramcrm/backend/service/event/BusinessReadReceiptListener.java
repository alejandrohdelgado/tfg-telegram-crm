package com.telegramcrm.backend.service.event;

import com.telegramcrm.backend.service.business.BusinessReadReceiptService;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class BusinessReadReceiptListener {

    private final BusinessReadReceiptService receiptService;

    public BusinessReadReceiptListener(BusinessReadReceiptService receiptService) {
        this.receiptService = receiptService;
    }

    @Async("telegramTaskExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onMessageRead(MessageReadEvent event) {
        receiptService.sendReceipt(event.messageId());
    }
}
