package com.telegramcrm.backend.web.business;

import com.telegramcrm.backend.service.business.BusinessConnectionService;
import com.telegramcrm.backend.web.dto.BusinessConnectionResponse;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/business/connections")
public class BusinessConnectionController {

    private final BusinessConnectionService connectionService;

    public BusinessConnectionController(BusinessConnectionService connectionService) {
        this.connectionService = connectionService;
    }

    @GetMapping
    public List<BusinessConnectionResponse> list() {
        return connectionService.findAll().stream()
                .map(BusinessConnectionResponse::from)
                .toList();
    }
}
