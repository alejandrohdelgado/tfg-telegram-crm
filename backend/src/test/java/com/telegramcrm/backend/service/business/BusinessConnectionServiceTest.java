package com.telegramcrm.backend.service.business;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.telegramcrm.backend.domain.BusinessConnection;
import com.telegramcrm.backend.repository.BusinessConnectionRepository;
import com.telegramcrm.backend.service.event.BusinessConnectionChangedEvent;
import com.telegramcrm.backend.telegram.TelegramBotApiClient;
import com.telegramcrm.backend.telegram.TelegramBusinessConnection;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
@RecordApplicationEvents
class BusinessConnectionServiceTest {

    @Autowired
    private BusinessConnectionService service;

    @Autowired
    private BusinessConnectionRepository repository;

    @Autowired
    private ApplicationEvents events;

    @MockitoBean
    private TelegramBotApiClient botApiClient;

    @Test
    void upsertStoresPermissionsAndPublishesEvent() {
        BusinessConnection connection =
                service.upsert("business-1", 555L, "asesor", true, true);

        assertThat(connection.isEnabled()).isTrue();
        assertThat(connection.isCanReply()).isTrue();
        assertThat(events.stream(BusinessConnectionChangedEvent.class)).hasSize(1);
    }

    @Test
    void upsertUpdatesExistingConnection() {
        service.upsert("business-1", 555L, "asesor", true, true);

        BusinessConnection updated =
                service.upsert("business-1", 555L, "asesor", false, false);

        assertThat(updated.isEnabled()).isFalse();
        assertThat(updated.isCanReply()).isFalse();
        assertThat(repository.findByBusinessConnectionId("business-1"))
                .hasValueSatisfying(connection ->
                        assertThat(connection.isEnabled()).isFalse());
    }

    @Test
    void resolveFetchesUnknownConnection() {
        when(botApiClient.getBusinessConnection("business-2")).thenReturn(
                new TelegramBusinessConnection(
                        "business-2",
                        new TelegramBusinessConnection.User(777L, "asesor2"),
                        888L,
                        true,
                        true));

        BusinessConnection connection = service.resolve("business-2");

        assertThat(connection.getUserId()).isEqualTo(777L);
        assertThat(connection.isEnabled()).isTrue();
        assertThat(connection.isCanReply()).isTrue();
    }

    @Test
    void resolveUsesStoredConnectionWithoutCallingTelegram() {
        service.upsert("business-3", 555L, "asesor", true, true);

        service.resolve("business-3");

        verifyNoInteractions(botApiClient);
    }
}
