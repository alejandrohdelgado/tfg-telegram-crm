package com.telegramcrm.backend.web.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.domain.MessageDeliveryStatus;
import com.telegramcrm.backend.domain.ConversationChannel;
import com.telegramcrm.backend.domain.MediaFile;
import com.telegramcrm.backend.domain.MediaKind;
import com.telegramcrm.backend.domain.MessageSender;
import com.telegramcrm.backend.service.ClientSummary;
import com.telegramcrm.backend.web.dto.ClientSummaryResponse;
import com.telegramcrm.backend.web.dto.MessageResponse;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class ConversationMapperTest {

    private static final UUID CLIENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID MESSAGE_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final OffsetDateTime CREATED_AT =
            OffsetDateTime.of(2026, 11, 30, 10, 15, 0, 0, ZoneOffset.UTC);

    @Test
    void mapsClientMessageWithAllFields() {
        Message message = message(MessageSender.CLIENT, MessageDeliveryStatus.DELIVERED);
        message.setReadByAdvisor(true);
        message.setDeliveredAt(CREATED_AT);
        message.setReadAt(CREATED_AT.plusMinutes(5));

        MessageResponse response = ConversationMapper.toMessageResponse(message);

        assertThat(response.id()).isEqualTo(MESSAGE_ID);
        assertThat(response.clientId()).isEqualTo(CLIENT_ID);
        assertThat(response.sender()).isEqualTo(MessageSender.CLIENT);
        assertThat(response.content()).isEqualTo("Hola, tengo una duda");
        assertThat(response.deliveryStatus()).isEqualTo(MessageDeliveryStatus.DELIVERED);
        assertThat(response.readByAdvisor()).isTrue();
        assertThat(response.readByClient()).isFalse();
        assertThat(response.createdAt()).isEqualTo(CREATED_AT);
        assertThat(response.sentAt()).isNull();
        assertThat(response.deliveredAt()).isEqualTo(CREATED_AT);
        assertThat(response.readAt()).isEqualTo(CREATED_AT.plusMinutes(5));
    }

    @Test
    void mapsAdvisorMessageWithNullTimestamps() {
        Message message = message(MessageSender.ADVISOR, MessageDeliveryStatus.PENDING);

        MessageResponse response = ConversationMapper.toMessageResponse(message);

        assertThat(response.sender()).isEqualTo(MessageSender.ADVISOR);
        assertThat(response.deliveryStatus()).isEqualTo(MessageDeliveryStatus.PENDING);
        assertThat(response.sentAt()).isNull();
        assertThat(response.deliveredAt()).isNull();
        assertThat(response.readAt()).isNull();
        assertThat(response.readByAdvisor()).isFalse();
        assertThat(response.readByClient()).isFalse();
    }

    @Test
    void mapsMediaMetadata() {
        Message message = message(MessageSender.CLIENT, MessageDeliveryStatus.DELIVERED);
        MediaFile media = new MediaFile(
                message, message.getClient(), "factura.pdf",
                "application/pdf", 10L, "ruta/factura.pdf");
        ReflectionTestUtils.setField(
                media, "id", UUID.fromString("55555555-5555-5555-5555-555555555555"));
        message.setMedia(media);

        MessageResponse response = ConversationMapper.toMessageResponse(message);

        assertThat(response.media()).isNotNull();
        assertThat(response.media().kind()).isEqualTo(MediaKind.DOCUMENT);
        assertThat(response.media().fileName()).isEqualTo("factura.pdf");
        assertThat(response.media().url())
                .isEqualTo("/api/v1/media/55555555-5555-5555-5555-555555555555");
    }

    @Test
    void mapsClientSummaryWithMessages() {
        ClientSummary summary = new ClientSummary(
                CLIENT_ID, "Asesoría Canarias", 123456789L, 3, CREATED_AT.plusHours(1),
                ConversationChannel.BOT, true, "campana", "+34600123456");

        ClientSummaryResponse response = ConversationMapper.toClientSummaryResponse(summary);

        assertThat(response.id()).isEqualTo(CLIENT_ID);
        assertThat(response.name()).isEqualTo("Asesoría Canarias");
        assertThat(response.telegramChatId()).isEqualTo(123456789L);
        assertThat(response.unreadCount()).isEqualTo(3);
        assertThat(response.lastMessageAt()).isEqualTo(CREATED_AT.plusHours(1));
        assertThat(response.channel()).isEqualTo(ConversationChannel.BOT);
        assertThat(response.canReply()).isTrue();
        assertThat(response.origin()).isEqualTo("campana");
        assertThat(response.contactPhone()).isEqualTo("+34600123456");
    }

    @Test
    void mapsClientSummaryWithoutMessages() {
        ClientSummary summary = new ClientSummary(
                CLIENT_ID, "Cliente sin historial", 987654321L, 0, null,
                ConversationChannel.BOT, true, null, null);

        ClientSummaryResponse response = ConversationMapper.toClientSummaryResponse(summary);

        assertThat(response.unreadCount()).isZero();
        assertThat(response.lastMessageAt()).isNull();
    }

    private Message message(MessageSender sender, MessageDeliveryStatus status) {
        Client client = new Client(123456789L, "Asesoría Canarias");
        ReflectionTestUtils.setField(client, "id", CLIENT_ID);
        Message message = new Message(client, sender, "Hola, tengo una duda");
        ReflectionTestUtils.setField(message, "id", MESSAGE_ID);
        ReflectionTestUtils.setField(message, "createdAt", CREATED_AT);
        message.setDeliveryStatus(status);
        return message;
    }
}
