package com.telegramcrm.backend.repository;

import com.telegramcrm.backend.domain.TelegramUpdate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TelegramUpdateRepository extends JpaRepository<TelegramUpdate, Long> {

    @Modifying
    @Query(value = """
            INSERT INTO telegram_updates (update_id) VALUES (:updateId)
            ON CONFLICT (update_id) DO NOTHING
            """, nativeQuery = true)
    int claim(@Param("updateId") long updateId);
}
