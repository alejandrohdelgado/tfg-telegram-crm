package com.telegramcrm.backend.config;

import java.nio.file.Path;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.media")
public record MediaProperties(
        String root,
        long maxDownloadBytes,
        long maxUploadBytes,
        List<String> allowedMimeTypes) {

    public MediaProperties {
        if (root == null || root.isBlank()) root = "media";
        if (maxDownloadBytes <= 0) maxDownloadBytes = 20L * 1024 * 1024;
        if (maxUploadBytes <= 0) maxUploadBytes = 50L * 1024 * 1024;
        if (allowedMimeTypes == null || allowedMimeTypes.isEmpty()) {
            allowedMimeTypes = List.of(
                    "image/jpeg", "image/png", "image/webp",
                    "application/pdf", "audio/ogg", "audio/mpeg",
                    "audio/mp4", "text/plain");
        }
    }

    public Path rootPath() {
        return Path.of(root).toAbsolutePath().normalize();
    }
}
