package com.telegramcrm.backend.web.messages;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.telegramcrm.backend.exception.BusinessReplyNotAllowedException;
import com.telegramcrm.backend.exception.ResourceNotFoundException;
import com.telegramcrm.backend.service.TypingService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(TypingController.class)
class TypingControllerTest {

    private static final UUID CLIENT_ID =
            UUID.fromString("33333333-3333-3333-3333-333333333333");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TypingService typingService;

    @Test
    void notifiesTypingWithNoContent() throws Exception {
        mockMvc.perform(post("/api/v1/clients/{clientId}/typing", CLIENT_ID))
                .andExpect(status().isNoContent());

        verify(typingService).notifyTyping(CLIENT_ID);
    }

    @Test
    void returns404ForUnknownClient() throws Exception {
        doThrow(new ResourceNotFoundException(
                "No existe un cliente con id " + CLIENT_ID))
                .when(typingService).notifyTyping(CLIENT_ID);

        mockMvc.perform(post("/api/v1/clients/{clientId}/typing", CLIENT_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void returns409WhenBusinessCannotReply() throws Exception {
        doThrow(new BusinessReplyNotAllowedException("ventana cerrada"))
                .when(typingService).notifyTyping(CLIENT_ID);

        mockMvc.perform(post("/api/v1/clients/{clientId}/typing", CLIENT_ID))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }
}
