package com.telegramcrm.backend.web;

import com.telegramcrm.backend.service.ClientService;
import com.telegramcrm.backend.web.dto.ClientSummaryResponse;
import com.telegramcrm.backend.web.mapper.ConversationMapper;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Listado de conversaciones del panel. Solo valida y delega en el servicio.
 */
@RestController
@RequestMapping("/api/v1/clients")
public class ClientController {

    private final ClientService clientService;

    public ClientController(ClientService clientService) {
        this.clientService = clientService;
    }

    @GetMapping
    public List<ClientSummaryResponse> list() {
        return clientService.listSummaries().stream()
                .map(ConversationMapper::toClientSummaryResponse)
                .toList();
    }
}
