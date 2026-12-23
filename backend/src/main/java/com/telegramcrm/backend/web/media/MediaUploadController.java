package com.telegramcrm.backend.web.media;

import com.telegramcrm.backend.domain.Message;
import com.telegramcrm.backend.service.media.MediaSendService;
import com.telegramcrm.backend.web.dto.MessageResponse;
import com.telegramcrm.backend.web.mapper.ConversationMapper;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/clients")
public class MediaUploadController {

    private final MediaSendService mediaSendService;

    public MediaUploadController(MediaSendService mediaSendService) {
        this.mediaSendService = mediaSendService;
    }

    @PostMapping(
            value = "/{clientId}/media",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MessageResponse> send(
            @PathVariable UUID clientId,
            @RequestPart("file") MultipartFile file,
            @RequestParam(value = "caption", required = false) String caption) {
        Message message = mediaSendService.send(clientId, file, caption);
        return ResponseEntity
                .created(URI.create("/api/v1/clients/" + clientId + "/messages"))
                .body(ConversationMapper.toMessageResponse(message));
    }
}
