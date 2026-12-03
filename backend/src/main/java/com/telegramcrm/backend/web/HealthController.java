package com.telegramcrm.backend.web;

import com.telegramcrm.backend.service.HealthService;
import com.telegramcrm.backend.web.dto.HealthResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Healthcheck público del panel. Actuator sigue disponible en /actuator/health.
 */
@RestController
@RequestMapping("/api/v1/health")
public class HealthController {

    private final HealthService healthService;

    public HealthController(HealthService healthService) {
        this.healthService = healthService;
    }

    @GetMapping
    public ResponseEntity<HealthResponse> health() {
        if (healthService.isDatabaseAvailable()) {
            return ResponseEntity.ok(HealthResponse.up());
        }
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(HealthResponse.down());
    }
}
