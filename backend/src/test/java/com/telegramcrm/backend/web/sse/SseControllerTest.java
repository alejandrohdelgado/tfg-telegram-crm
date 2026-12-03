package com.telegramcrm.backend.web.sse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.telegramcrm.backend.config.SseProperties;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

class SseControllerTest {

    @Test
    void returnsEventStreamWithAntiBufferingHeaders() {
        ConversationStreamService streamService = mock(ConversationStreamService.class);
        SseEmitter emitter = new SseEmitter(0L);
        when(streamService.open(any())).thenReturn(emitter);
        SseController controller =
                new SseController(streamService, new SseProperties(5000, 100, 15000, 60000));

        ResponseEntity<SseEmitter> response = controller.events();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getContentType())
                .isEqualTo(MediaType.parseMediaType("text/event-stream;charset=UTF-8"));
        assertThat(response.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-cache");
        assertThat(response.getHeaders().getFirst("X-Accel-Buffering")).isEqualTo("no");
        assertThat(response.getBody()).isSameAs(emitter);
    }

    @Test
    void usesConfiguredEmitterTimeout() {
        ConversationStreamService streamService = mock(ConversationStreamService.class);
        when(streamService.open(any())).thenReturn(new SseEmitter(0L));
        SseController controller =
                new SseController(streamService, new SseProperties(5000, 100, 15000, 30000));
        ArgumentCaptor<SseEmitter> captor = ArgumentCaptor.forClass(SseEmitter.class);

        controller.events();

        verify(streamService).open(captor.capture());
        assertThat(captor.getValue().getTimeout()).isEqualTo(30000L);
    }
}
