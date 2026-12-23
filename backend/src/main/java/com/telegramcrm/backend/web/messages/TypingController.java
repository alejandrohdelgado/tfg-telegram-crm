package com.telegramcrm.backend.web.messages;

import com.telegramcrm.backend.service.TypingService;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/clients")
public class TypingController {

    private final TypingService typingService;

    public TypingController(TypingService typingService) {
        this.typingService = typingService;
    }

    @PostMapping("/{clientId}/typing")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void notifyTyping(@PathVariable UUID clientId) {
        typingService.notifyTyping(clientId);
    }
}
