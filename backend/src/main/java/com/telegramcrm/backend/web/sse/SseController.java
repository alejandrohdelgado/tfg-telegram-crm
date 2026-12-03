package com.telegramcrm.backend.web.sse;

import com.telegramcrm.backend.config.SseProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Stream global de eventos del panel. El navegador reconecta solo y recibe un
 * snapshot nuevo en cada conexión.
 */
@RestController
@RequestMapping("/api/v1/events")
public class SseController {

    private static final MediaType EVENT_STREAM_UTF8 =
            MediaType.parseMediaType("text/event-stream;charset=UTF-8");

    private final ConversationStreamService streamService;
    private final SseProperties properties;

    public SseController(ConversationStreamService streamService, SseProperties properties) {
        this.streamService = streamService;
        this.properties = properties;
    }

    @GetMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> events() {
        SseEmitter emitter = streamService.open(new SseEmitter(properties.emitterTimeoutMs()));
        return ResponseEntity.ok()
                .contentType(EVENT_STREAM_UTF8)
                .header(HttpHeaders.CACHE_CONTROL, "no-cache")
                .header("X-Accel-Buffering", "no")
                .body(emitter);
    }
}
