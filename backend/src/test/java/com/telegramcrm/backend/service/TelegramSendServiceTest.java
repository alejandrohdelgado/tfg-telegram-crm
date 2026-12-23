package com.telegramcrm.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.telegramcrm.backend.domain.BusinessConnection;
import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.MediaFile;
import com.telegramcrm.backend.domain.MediaKind;
import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.domain.MessageDeliveryStatus;
import com.telegramcrm.backend.repository.MediaFileRepository;
import com.telegramcrm.backend.repository.MessageRetryRepository;
import com.telegramcrm.backend.service.business.BusinessConnectionService;
import com.telegramcrm.backend.service.event.MessageDeliveryStatusChangedEvent;
import com.telegramcrm.backend.service.media.MediaStorageService;
import com.telegramcrm.backend.telegram.TelegramApiResponse;
import com.telegramcrm.backend.telegram.TelegramBotApiClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import jakarta.persistence.EntityManager;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
@RecordApplicationEvents
class TelegramSendServiceTest {

    @Autowired
    private TelegramSendService sendService;

    @Autowired
    private ClientService clientService;

    @Autowired
    private MessageService messageService;

    @Autowired
    private MessageRetryRepository retryRepository;

    @Autowired
    private MessageRetryService retryService;

    @Autowired
    private BusinessConnectionService connectionService;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private MediaFileRepository mediaRepository;

    @MockitoBean
    private MediaStorageService mediaStorage;

    @TempDir
    Path tempDir;

    @Autowired
    private ApplicationEvents events;

    @MockitoBean
    private TelegramBotApiClient botApiClient;

    @Test
    void marksAdvisorMessageAsSent() {
        Client client = clientService.createClient(940001L, "Ana");
        Message message = messageService.recordAdvisorMessage(client.getId(), "Hola");
        when(botApiClient.sendMessage(940001L, "Hola"))
                .thenReturn(new TelegramApiResponse(true, null, null, null));

        sendService.sendIfAdvisor(message.getId());

        Message updated = messageService.getConversation(client.getId()).getFirst();
        assertThat(updated.getDeliveryStatus()).isEqualTo(MessageDeliveryStatus.SENT);
        assertThat(updated.getSentAt()).isNotNull();
        assertThat(retryRepository.findById(message.getId())).isEmpty();
        assertThat(events.stream(MessageDeliveryStatusChangedEvent.class)).hasSize(1);
    }

    @Test
    void keepsPendingWhenTelegramFails() {
        Client client = clientService.createClient(940002L, "Ana");
        Message message = messageService.recordAdvisorMessage(client.getId(), "Hola");
        when(botApiClient.sendMessage(940002L, "Hola"))
                .thenThrow(new IllegalStateException("Telegram caído"));

        sendService.sendIfAdvisor(message.getId());

        Message updated = messageService.getConversation(client.getId()).getFirst();
        assertThat(updated.getDeliveryStatus()).isEqualTo(MessageDeliveryStatus.PENDING);
        assertThat(updated.getSentAt()).isNull();
        assertThat(retryRepository.findById(message.getId()).orElseThrow()
                .getCycleAttemptCount()).isEqualTo(1);
    }

    @Test
    void ignoresClientMessages() {
        Client client = clientService.createClient(940003L, "Ana");
        Message message = messageService.recordClientMessage(client.getId(), "Hola");

        sendService.sendIfAdvisor(message.getId());

        verifyNoInteractions(botApiClient);
    }

    @Test
    void manualRetryResetsFailedAdvisorMessage() {
        Client client = clientService.createClient(940004L, "Ana");
        Message message = messageService.recordAdvisorMessage(client.getId(), "Hola");
        messageService.updateDeliveryStatus(message.getId(), MessageDeliveryStatus.FAILED);
        for (int i = 0; i < 5; i++) {
            retryService.recordFailure(message.getId(), "500", 0);
        }

        Message retried = sendService.retryManually(message.getId());

        assertThat(retried.getDeliveryStatus()).isEqualTo(MessageDeliveryStatus.PENDING);
        var state = retryRepository.findById(message.getId()).orElseThrow();
        assertThat(state.getCycleAttemptCount()).isZero();
        assertThat(state.getCycleStatus()).isEqualTo("PENDING");
        assertThat(state.getNextAttemptAt()).isNotNull();
        assertThat(events.stream(MessageDeliveryStatusChangedEvent.class)).hasSize(1);
    }

    @Test
    void sendsBusinessAdvisorMessageThroughBusinessConnection() {
        BusinessConnection connection = connectionService.upsert(
                "business-1", 555L, "asesor", true, true);
        Client client = clientService.findOrCreateBusinessClient(
                connection, 940006L, "Ana");
        messageService.recordClientMessage(client.getId(), "Consulta");
        Message message = messageService.recordAdvisorMessage(
                client.getId(), "Respuesta");
        when(botApiClient.sendBusinessMessage(
                "business-1", 940006L, "Respuesta"))
                .thenReturn(new TelegramApiResponse(true, null, null, null));

        sendService.sendIfAdvisor(message.getId());

        Message updated = messageService.getConversation(client.getId())
                .stream()
                .filter(candidate -> candidate.getId().equals(message.getId()))
                .findFirst()
                .orElseThrow();
        assertThat(updated.getDeliveryStatus())
                .isEqualTo(MessageDeliveryStatus.SENT);
    }

    @Test
    void sendsAdvisorMediaMessage() throws IOException {
        Client client = clientService.createClient(940007L, "Ana");
        Message message = messageService.recordAdvisorMessage(client.getId(), "Documento");
        Path file = Files.writeString(tempDir.resolve("factura.pdf"), "pdf");
        mediaRepository.save(new MediaFile(
                message, client, "factura.pdf", "application/pdf", 3L,
                "ruta/factura.pdf"));
        entityManager.flush();
        entityManager.clear();
        when(mediaStorage.resolve("ruta/factura.pdf")).thenReturn(file);
        when(botApiClient.sendMedia(
                MediaKind.DOCUMENT, 940007L, null, file, "factura.pdf", "Documento"))
                .thenReturn(new TelegramApiResponse(true, null, null, null));

        sendService.sendIfAdvisor(message.getId());

        Message updated = messageService.getConversation(client.getId()).getFirst();
        assertThat(updated.getDeliveryStatus()).isEqualTo(MessageDeliveryStatus.SENT);
    }

    @Test
    void missingMediaFileIsScheduledForRetry() {
        Client client = clientService.createClient(940008L, "Ana");
        Message message = messageService.recordAdvisorMessage(client.getId(), "Documento");
        mediaRepository.save(new MediaFile(
                message, client, "factura.pdf", "application/pdf", 3L,
                "ruta/ausente.pdf"));
        entityManager.flush();
        entityManager.clear();
        when(mediaStorage.resolve("ruta/ausente.pdf"))
                .thenReturn(tempDir.resolve("ausente.pdf"));

        sendService.sendIfAdvisor(message.getId());

        Message updated = messageService.getConversation(client.getId()).getFirst();
        assertThat(updated.getDeliveryStatus()).isEqualTo(MessageDeliveryStatus.PENDING);
        assertThat(retryRepository.findById(message.getId()).orElseThrow()
                .getCycleAttemptCount()).isEqualTo(1);
    }

    @Test
    void mediaSendFailureIsScheduledForRetry() throws IOException {
        Client client = clientService.createClient(940009L, "Ana");
        Message message = messageService.recordAdvisorMessage(client.getId(), "Documento");
        Path file = Files.writeString(tempDir.resolve("factura2.pdf"), "pdf");
        mediaRepository.save(new MediaFile(
                message, client, "factura2.pdf", "application/pdf", 3L,
                "ruta/factura2.pdf"));
        entityManager.flush();
        entityManager.clear();
        when(mediaStorage.resolve("ruta/factura2.pdf")).thenReturn(file);
        when(botApiClient.sendMedia(
                MediaKind.DOCUMENT, 940009L, null, file, "factura2.pdf", "Documento"))
                .thenThrow(new IllegalStateException("caído"));

        sendService.sendIfAdvisor(message.getId());

        Message updated = messageService.getConversation(client.getId()).getFirst();
        assertThat(updated.getDeliveryStatus()).isEqualTo(MessageDeliveryStatus.PENDING);
        assertThat(retryRepository.findById(message.getId()).orElseThrow()
                .getCycleAttemptCount()).isEqualTo(1);
    }

    @Test
    void manualRetryRejectsNonFailedMessage() {
        Client client = clientService.createClient(940005L, "Ana");
        Message message = messageService.recordAdvisorMessage(client.getId(), "Hola");

        assertThatThrownBy(() -> sendService.retryManually(message.getId()))
                .isInstanceOf(IllegalStateException.class);
    }
}
