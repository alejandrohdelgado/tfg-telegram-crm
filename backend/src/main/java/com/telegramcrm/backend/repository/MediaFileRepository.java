package com.telegramcrm.backend.repository;

import com.telegramcrm.backend.domain.MediaFile;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MediaFileRepository extends JpaRepository<MediaFile, UUID> {

    Optional<MediaFile> findByClientIdAndFileUniqueId(UUID clientId, String fileUniqueId);

    Optional<MediaFile> findByClientIdAndSha256(UUID clientId, String sha256);

    Optional<MediaFile> findByMessageId(UUID messageId);
}
