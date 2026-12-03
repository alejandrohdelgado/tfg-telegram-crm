package com.telegramcrm.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.exception.DuplicateClientException;
import com.telegramcrm.backend.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class ClientServiceTest {

    @Autowired
    private ClientService clientService;

    @Test
    void createClientPersistsNormalizedData() {
        Client client = clientService.createClient(900001L, "  Asesoría Canarias  ");

        assertThat(client.getId()).isNotNull();
        assertThat(client.getTelegramChatId()).isEqualTo(900001L);
        assertThat(client.getName()).isEqualTo("Asesoría Canarias");
        assertThat(client.getCreatedAt()).isNotNull();
        assertThat(client.getUpdatedAt()).isNotNull();
    }

    @Test
    void createClientRejectsDuplicateTelegramChatId() {
        clientService.createClient(900002L, "Cliente uno");

        assertThatThrownBy(() -> clientService.createClient(900002L, "Cliente dos"))
                .isInstanceOf(DuplicateClientException.class);
    }

    @Test
    void createClientRejectsBlankName() {
        assertThatThrownBy(() -> clientService.createClient(900003L, "   "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void createClientRejectsNullTelegramChatId() {
        assertThatThrownBy(() -> clientService.createClient(null, "Cliente"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void getByTelegramChatIdThrowsWhenMissing() {
        assertThatThrownBy(() -> clientService.getByTelegramChatId(999999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
