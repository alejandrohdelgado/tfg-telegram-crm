package com.telegramcrm.backend.repository;

import com.telegramcrm.backend.domain.MessageRetryState;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MessageRetryRepository extends JpaRepository<MessageRetryState, UUID> {

    List<MessageRetryState> findByCycleStatusAndNextAttemptAtLessThanEqual(
            String cycleStatus, OffsetDateTime now);
}
