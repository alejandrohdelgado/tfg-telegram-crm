package com.telegramcrm.backend.web.media;

import com.telegramcrm.backend.service.media.MediaContentService;
import com.telegramcrm.backend.service.media.MediaContentService.MediaContent;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/media")
public class MediaController {

    private final MediaContentService mediaContentService;

    public MediaController(MediaContentService mediaContentService) {
        this.mediaContentService = mediaContentService;
    }

    @GetMapping("/{mediaId}")
    public ResponseEntity<Resource> download(@PathVariable UUID mediaId) {
        MediaContent content = mediaContentService.load(mediaId);
        boolean inline = content.mimeType().startsWith("image/")
                || content.mimeType().startsWith("audio/");
        ContentDisposition disposition = (inline
                        ? ContentDisposition.inline()
                        : ContentDisposition.attachment())
                .filename(content.fileName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(content.mimeType()))
                .contentLength(content.sizeBytes())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(new FileSystemResource(content.path()));
    }
}
