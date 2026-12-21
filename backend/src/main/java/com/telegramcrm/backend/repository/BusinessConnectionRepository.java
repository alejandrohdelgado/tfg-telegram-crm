package com.telegramcrm.backend.repository;

import com.telegramcrm.backend.domain.BusinessConnection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BusinessConnectionRepository
        extends JpaRepository<BusinessConnection, UUID> {

    Optional<BusinessConnection> findByBusinessConnectionId(String businessConnectionId);

    List<BusinessConnection> findAllByOrderByUpdatedAtDesc();
}
