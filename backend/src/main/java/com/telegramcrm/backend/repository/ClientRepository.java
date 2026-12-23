package com.telegramcrm.backend.repository;

import com.telegramcrm.backend.domain.Client;
import com.telegramcrm.backend.domain.ConversationChannel;
import com.telegramcrm.backend.domain.MessageSender;
import com.telegramcrm.backend.service.ClientSummary;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClientRepository extends JpaRepository<Client, UUID> {

    Optional<Client> findByTelegramChatIdAndChannel(
            Long telegramChatId, ConversationChannel channel);

    boolean existsByTelegramChatIdAndChannel(
            Long telegramChatId, ConversationChannel channel);

    Optional<Client> findByTelegramChatIdAndBusinessConnectionId(
            Long telegramChatId, UUID businessConnectionId);

    /**
     * Resumen de todas las conversaciones en una sola consulta: un mensaje de
     * cliente sin leer cuenta para {@code unreadCount} y la fecha del último
     * mensaje (de cualquier remitente) ordena la lista. Los clientes sin
     * mensajes quedan al final.
     */
    @Query("""
            select new com.telegramcrm.backend.service.ClientSummary(
                c.id,
                c.name,
                c.telegramChatId,
                count(case when m.sender = :sender and m.readByAdvisor = false then m.id end),
                max(m.createdAt),
                c.channel,
                case when c.channel = :botChannel then true
                     when bc.enabled = true and bc.canReply = true
                          and max(case when m.sender = :sender then m.createdAt end) > :windowStart
                     then true else false end,
                c.origin,
                c.contactPhone)
            from Client c
            left join Message m on m.client = c
            left join c.businessConnection bc
            group by c.id, c.name, c.telegramChatId, c.channel, bc.enabled, bc.canReply,
                     c.origin, c.contactPhone
            order by max(m.createdAt) desc nulls last, c.id asc
            """)
    List<ClientSummary> findClientSummaries(
            @Param("sender") MessageSender sender,
            @Param("windowStart") OffsetDateTime windowStart,
            @Param("botChannel") ConversationChannel botChannel);

    /**
     * Mismo resumen que {@link #findClientSummaries(MessageSender)} pero para un
     * único cliente. Evita cargar todas las conversaciones al emitir un evento.
     */
    @Query("""
            select new com.telegramcrm.backend.service.ClientSummary(
                c.id,
                c.name,
                c.telegramChatId,
                count(case when m.sender = :sender and m.readByAdvisor = false then m.id end),
                max(m.createdAt),
                c.channel,
                case when c.channel = :botChannel then true
                     when bc.enabled = true and bc.canReply = true
                          and max(case when m.sender = :sender then m.createdAt end) > :windowStart
                     then true else false end,
                c.origin,
                c.contactPhone)
            from Client c
            left join Message m on m.client = c
            left join c.businessConnection bc
            where c.id = :clientId
            group by c.id, c.name, c.telegramChatId, c.channel, bc.enabled, bc.canReply,
                     c.origin, c.contactPhone
            """)
    Optional<ClientSummary> findClientSummaryById(
            @Param("clientId") UUID clientId,
            @Param("sender") MessageSender sender,
            @Param("windowStart") OffsetDateTime windowStart,
            @Param("botChannel") ConversationChannel botChannel);
}
