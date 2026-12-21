package com.telegramcrm.backend.web.business;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.telegramcrm.backend.domain.BusinessConnection;
import com.telegramcrm.backend.service.business.BusinessConnectionService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(BusinessConnectionController.class)
class BusinessConnectionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BusinessConnectionService connectionService;

    @Test
    void listsConnectionsWithContractFields() throws Exception {
        BusinessConnection connection =
                new BusinessConnection("business-1", 555L, "asesor");
        connection.updatePermissions(true, true, true);
        when(connectionService.findAll()).thenReturn(List.of(connection));

        mockMvc.perform(get("/api/v1/business/connections"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].businessConnectionId").value("business-1"))
                .andExpect(jsonPath("$[0].username").value("asesor"))
                .andExpect(jsonPath("$[0].enabled").value(true))
                .andExpect(jsonPath("$[0].canReply").value(true))
                .andExpect(jsonPath("$[0].canReadMessages").value(true));
    }
}
