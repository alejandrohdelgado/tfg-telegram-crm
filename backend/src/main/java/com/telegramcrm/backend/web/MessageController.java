package com.telegramcrm.backend.web;

import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.service.MessageService;
import com.telegramcrm.backend.service.TelegramSendService;
import com.telegramcrm.backend.web.dto.CreateMessageRequest;
import com.telegramcrm.backend.web.dto.MessageResponse;
import com.telegramcrm.backend.web.mapper.ConversationMapper;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Conversación de un cliente. El controlador solo delega en el servicio.
 */
@RestController
@RequestMapping("/api/v1")
public class MessageController {

    private final MessageService messageService;
    private final TelegramSendService telegramSendService;

    public MessageController(
            MessageService messageService,
            TelegramSendService telegramSendService) {
        this.messageService = messageService;
        this.telegramSendService = telegramSendService;
    }

    @GetMapping("/clients/{clientId}/messages")
    public List<MessageResponse> list(@PathVariable UUID clientId) {
        return messageService.getConversation(clientId).stream()
                .map(ConversationMapper::toMessageResponse)
                .toList();
    }

    @PostMapping("/clients/{clientId}/messages")
    public ResponseEntity<MessageResponse> create(
            @PathVariable UUID clientId,
            @Valid @RequestBody CreateMessageRequest request) {
        Message message = messageService.recordAdvisorMessage(clientId, request.content());
        MessageResponse body = ConversationMapper.toMessageResponse(message);
        URI location = URI.create("/api/v1/clients/" + clientId + "/messages");
        return ResponseEntity.created(location).body(body);
    }

    @PatchMapping("/messages/{messageId}/read")
    public MessageResponse markAsRead(@PathVariable UUID messageId) {
        return ConversationMapper.toMessageResponse(
                messageService.markReadByAdvisor(messageId));
    }

    @PostMapping("/messages/{messageId}/retry")
    public MessageResponse retry(@PathVariable UUID messageId) {
        return ConversationMapper.toMessageResponse(
                telegramSendService.retryManually(messageId));
    }
}
