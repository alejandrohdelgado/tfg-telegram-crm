package com.telegramcrm.backend.repository;

import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.domain.MessageSender;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MessageRepository extends JpaRepository<Message, UUID> {

    List<Message> findByClientIdOrderByCreatedAtAscIdAsc(UUID clientId);

    List<Message> findByClientIdAndSenderAndReadByAdvisorFalseOrderByCreatedAtAsc(
            UUID clientId, MessageSender sender);

    List<Message> findByClientIdAndSenderAndReadByClientFalseOrderByCreatedAtAsc(
            UUID clientId, MessageSender sender);

    long countByClientIdAndSenderAndReadByAdvisorFalse(UUID clientId, MessageSender sender);

    long countByClientIdAndSenderAndReadByClientFalse(UUID clientId, MessageSender sender);
}
