package com.telegramcrm.backend.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.telegramcrm.backend.domain.BusinessConnection;
import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.ConversationChannel;
import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.domain.MessageSender;
import com.telegramcrm.backend.service.ClientSummary;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class ClientSummaryQueryTest {

    private static final OffsetDateTime BASE =
            OffsetDateTime.of(2026, 12, 1, 10, 0, 0, 0, ZoneOffset.UTC);

    @Autowired
    private ClientRepository clientRepository;

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private BusinessConnectionRepository businessConnectionRepository;

    @Test
    void countsOnlyUnreadClientMessagesAndTakesLastMessageOfAnySender() {
        Client withMessages = clientRepository.save(new Client(910001L, "Con mensajes"));
        Client withoutMessages = clientRepository.save(new Client(910002L, "Sin mensajes"));
        saveMessage(withMessages, MessageSender.CLIENT, false, BASE);
        saveMessage(withMessages, MessageSender.CLIENT, true, BASE.plusMinutes(5));
        saveMessage(withMessages, MessageSender.ADVISOR, false, BASE.plusMinutes(10));

        List<ClientSummary> summaries = summariesFor(withMessages, withoutMessages);

        ClientSummary summary = summaryFor(summaries, withMessages);
        assertThat(summary.unreadCount()).isEqualTo(1);
        assertThat(summary.lastMessageAt()).isEqualTo(BASE.plusMinutes(10));

        ClientSummary empty = summaryFor(summaries, withoutMessages);
        assertThat(empty.unreadCount()).isZero();
        assertThat(empty.lastMessageAt()).isNull();
    }

    @Test
    void ordersByLastMessageDescendingWithClientsWithoutMessagesLast() {
        Client older = clientRepository.save(new Client(910011L, "Antiguo"));
        Client newer = clientRepository.save(new Client(910012L, "Reciente"));
        Client withoutMessages = clientRepository.save(new Client(910013L, "Sin mensajes"));
        saveMessage(older, MessageSender.CLIENT, false, BASE);
        saveMessage(newer, MessageSender.ADVISOR, false, BASE.plusHours(1));

        List<ClientSummary> summaries = summariesFor(older, newer, withoutMessages);

        assertThat(summaries)
                .extracting(ClientSummary::id)
                .containsExactly(newer.getId(), older.getId(), withoutMessages.getId());
    }

    @Test
    void findsSummaryForSingleClientAndEmptyForUnknown() {
        Client withMessages = clientRepository.save(new Client(910021L, "Con mensajes"));
        Client withoutMessages = clientRepository.save(new Client(910022L, "Sin mensajes"));
        saveMessage(withMessages, MessageSender.CLIENT, false, BASE);
        saveMessage(withMessages, MessageSender.CLIENT, true, BASE.plusMinutes(5));
        saveMessage(withMessages, MessageSender.ADVISOR, false, BASE.plusMinutes(10));

        ClientSummary summary = clientRepository
                .findClientSummaryById(withMessages.getId(), MessageSender.CLIENT,
                        BASE.minusHours(23), ConversationChannel.BOT)
                .orElseThrow();
        assertThat(summary.unreadCount()).isEqualTo(1);
        assertThat(summary.lastMessageAt()).isEqualTo(BASE.plusMinutes(10));

        ClientSummary empty = clientRepository
                .findClientSummaryById(withoutMessages.getId(), MessageSender.CLIENT,
                        BASE.minusHours(23), ConversationChannel.BOT)
                .orElseThrow();
        assertThat(empty.unreadCount()).isZero();
        assertThat(empty.lastMessageAt()).isNull();

        assertThat(clientRepository.findClientSummaryById(
                UUID.randomUUID(), MessageSender.CLIENT,
                BASE.minusHours(23), ConversationChannel.BOT))
                .isEmpty();
    }

    @Test
    void businessSummaryCanReplyOnlyInsideWindow() {
        BusinessConnection connection = businessConnectionRepository.save(
                new BusinessConnection("b-1", 555L, "asesor"));
        connection.updatePermissions(true, true, true);

        Client recent = clientRepository.save(new Client(
                920001L, "Reciente", ConversationChannel.BUSINESS, connection));
        saveMessage(recent, MessageSender.CLIENT, false, BASE);
        Client old = clientRepository.save(new Client(
                920002L, "Antiguo", ConversationChannel.BUSINESS, connection));
        saveMessage(old, MessageSender.CLIENT, false, BASE.minusHours(25));

        ClientSummary recentSummary = clientRepository
                .findClientSummaryById(recent.getId(), MessageSender.CLIENT,
                        BASE.minusHours(23), ConversationChannel.BOT)
                .orElseThrow();
        ClientSummary oldSummary = clientRepository
                .findClientSummaryById(old.getId(), MessageSender.CLIENT,
                        BASE.minusHours(23), ConversationChannel.BOT)
                .orElseThrow();

        assertThat(recentSummary.channel()).isEqualTo(ConversationChannel.BUSINESS);
        assertThat(recentSummary.canReply()).isTrue();
        assertThat(oldSummary.canReply()).isFalse();
    }

    @Test
    void exposesOriginAndContactOfTheClient() {
        Client client = new Client(910031L, "Con datos");
        client.setOrigin("campana");
        client.setContactPhone("+34600123456");
        clientRepository.save(client);

        ClientSummary summary = summariesFor(client).getFirst();

        assertThat(summary.origin()).isEqualTo("campana");
        assertThat(summary.contactPhone()).isEqualTo("+34600123456");
    }

    private void saveMessage(Client client, MessageSender sender, boolean readByAdvisor,
            OffsetDateTime createdAt) {
        Message message = new Message(client, sender, "Mensaje de prueba");
        message.setReadByAdvisor(readByAdvisor);
        ReflectionTestUtils.setField(message, "createdAt", createdAt);
        messageRepository.save(message);
    }

    private List<ClientSummary> summariesFor(Client... clients) {
        Set<UUID> ids = Arrays.stream(clients)
                .map(Client::getId)
                .collect(Collectors.toSet());
        return clientRepository.findClientSummaries(
                        MessageSender.CLIENT,
                        BASE.minusHours(23),
                        ConversationChannel.BOT).stream()
                .filter(summary -> ids.contains(summary.id()))
                .toList();
    }

    private ClientSummary summaryFor(List<ClientSummary> summaries, Client client) {
        return summaries.stream()
                .filter(summary -> summary.id().equals(client.getId()))
                .findFirst()
                .orElseThrow();
    }
}
