package com.telegramcrm.backend.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Texto que el asesor envía a un cliente. Se recorta antes de persistir.
 */
public record CreateMessageRequest(
        @NotBlank(message = "El contenido es obligatorio")
        @Size(max = 4096, message = "El contenido no puede superar los 4096 caracteres")
        String content) {
}
