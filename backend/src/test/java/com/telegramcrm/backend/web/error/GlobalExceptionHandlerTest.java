package com.telegramcrm.backend.web.error;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.telegramcrm.backend.exception.DuplicateClientException;
import com.telegramcrm.backend.exception.MediaTooLargeException;
import com.telegramcrm.backend.exception.MediaTypeNotAllowedException;
import com.telegramcrm.backend.exception.ResourceNotFoundException;
import com.telegramcrm.backend.exception.SnapshotUnavailableException;
import com.telegramcrm.backend.web.dto.CreateMessageRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(controllers = GlobalExceptionHandlerTest.ThrowingController.class)
@Import(GlobalExceptionHandlerTest.ThrowingController.class)
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void validationErrorReturns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/errors/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Bad Request"))
                .andExpect(jsonPath("$.errors.content").value("El contenido es obligatorio"))
                .andExpect(jsonPath("$.instance").value("/errors/validation"));
    }

    @Test
    void unreadableBodyReturns400WithoutParserDetails() throws Exception {
        mockMvc.perform(post("/errors/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El cuerpo de la solicitud no es válido"))
                .andExpect(content().string(not(containsString("JsonParseException"))));
    }

    @Test
    void malformedUuidReturns400() throws Exception {
        mockMvc.perform(get("/errors/type-mismatch/not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El parámetro 'id' tiene un formato inválido"));
    }

    @Test
    void illegalArgumentReturns400() throws Exception {
        mockMvc.perform(get("/errors/illegal-argument"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("content es obligatorio"));
    }

    @Test
    void notFoundReturns404() throws Exception {
        mockMvc.perform(get("/errors/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Not Found"))
                .andExpect(jsonPath("$.detail").value("No existe un cliente con id 123"));
    }

    @Test
    void duplicateClientReturns409() throws Exception {
        mockMvc.perform(get("/errors/duplicate"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflict"))
                .andExpect(jsonPath("$.detail")
                        .value("Ya existe un cliente con telegram_chat_id 123456789"));
    }

    @Test
    void illegalStateReturns409() throws Exception {
        mockMvc.perform(get("/errors/illegal-state"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("El mensaje no puede marcarse como leído"));
    }

    @Test
    void snapshotUnavailableReturns503WithoutInternalDetails() throws Exception {
        mockMvc.perform(get("/errors/snapshot").accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Service Unavailable"))
                .andExpect(jsonPath("$.detail").value("El estado del panel no está disponible"))
                .andExpect(content().string(not(containsString("SECRETO-SNAPSHOT"))))
                .andExpect(content().string(not(containsString("SQL"))));
    }

    @Test
    void unexpectedErrorReturns500WithoutInternalDetails() throws Exception {
        mockMvc.perform(get("/errors/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("Se ha producido un error interno"))
                .andExpect(jsonPath("$.instance").value("/errors/boom"))
                .andExpect(content().string(not(containsString("SECRETO-INTERNO"))))
                .andExpect(content().string(not(containsString("RuntimeException"))))
                .andExpect(content().string(not(containsString("at com.telegramcrm"))));
    }

    @Test
    void unsupportedMethodReturns405() throws Exception {
        mockMvc.perform(get("/errors/validation"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.title").value("Method Not Allowed"))
                .andExpect(jsonPath("$.detail").value("El método HTTP no está soportado"))
                .andExpect(jsonPath("$.instance").value("/errors/validation"));
    }

    @Test
    void unsupportedMediaTypeReturns415() throws Exception {
        mockMvc.perform(post("/errors/validation")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("hola"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.title").value("Unsupported Media Type"))
                .andExpect(jsonPath("$.detail").value("El tipo de contenido no está soportado"));
    }

    @Test
    void mediaTooLargeReturns413() throws Exception {
        mockMvc.perform(get("/errors/media-too-large"))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.title").value("Payload Too Large"));
    }

    @Test
    void mediaTypeNotAllowedReturns415() throws Exception {
        mockMvc.perform(get("/errors/media-type"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.title").value("Unsupported Media Type"));
    }

    @RestController
    static class ThrowingController {

        @PostMapping("/errors/validation")
        void validation(@Valid @RequestBody CreateMessageRequest request) {
        }

        @GetMapping("/errors/type-mismatch/{id}")
        void typeMismatch(@PathVariable UUID id) {
        }

        @GetMapping("/errors/not-found")
        void notFound() {
            throw new ResourceNotFoundException("No existe un cliente con id 123");
        }

        @GetMapping("/errors/duplicate")
        void duplicate() {
            throw new DuplicateClientException(123456789L);
        }

        @GetMapping("/errors/illegal-state")
        void illegalState() {
            throw new IllegalStateException("El mensaje no puede marcarse como leído");
        }

        @GetMapping("/errors/illegal-argument")
        void illegalArgument() {
            throw new IllegalArgumentException("content es obligatorio");
        }

        @GetMapping("/errors/boom")
        void boom() {
            throw new RuntimeException("SECRETO-INTERNO");
        }

        @GetMapping("/errors/snapshot")
        void snapshot() {
            throw new SnapshotUnavailableException("SECRETO-SNAPSHOT SQL");
        }

        @GetMapping("/errors/media-too-large")
        void mediaTooLarge() {
            throw new MediaTooLargeException();
        }

        @GetMapping("/errors/media-type")
        void mediaType() {
            throw new MediaTypeNotAllowedException();
        }
    }
}
