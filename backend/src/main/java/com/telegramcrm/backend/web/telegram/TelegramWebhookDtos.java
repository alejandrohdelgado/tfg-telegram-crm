package com.telegramcrm.backend.web.telegram;

import com.fasterxml.jackson.annotation.JsonProperty;

public final class TelegramWebhookDtos {

    private TelegramWebhookDtos() {
    }

    public record TelegramUpdateRequest(
            @JsonProperty("update_id") Long updateId,
            TelegramMessageRequest message,
            @JsonProperty("business_connection") TelegramBusinessConnectionRequest businessConnection,
            @JsonProperty("business_message") TelegramBusinessMessageRequest businessMessage,
            @JsonProperty("callback_query") TelegramCallbackQueryRequest callbackQuery,
            @JsonProperty("deleted_business_messages") TelegramDeletedBusinessMessagesRequest deletedBusinessMessages) {
    }

    public record TelegramCallbackQueryRequest(
            String id,
            TelegramUserRequest from,
            TelegramMessageRequest message,
            String data) {
    }

    public record TelegramDeletedBusinessMessagesRequest(
            @JsonProperty("business_connection_id") String businessConnectionId,
            TelegramChatRequest chat,
            @JsonProperty("message_ids") java.util.List<Long> messageIds) {
    }

    public record TelegramBusinessMessageRequest(
            @JsonProperty("message_id") Long messageId,
            @JsonProperty("business_connection_id") String businessConnectionId,
            TelegramChatRequest chat,
            @JsonProperty("from") TelegramUserRequest from,
            String text,
            String caption,
            TelegramDocumentRequest document,
            java.util.List<TelegramPhotoSizeRequest> photo,
            TelegramVoiceRequest voice,
            TelegramContactRequest contact) {
    }

    public record TelegramBusinessConnectionRequest(
            String id,
            TelegramUserRequest user,
            @JsonProperty("user_chat_id") Long userChatId,
            @JsonProperty("is_enabled") Boolean isEnabled,
            @JsonProperty("can_reply") Boolean canReply) {
    }

    public record TelegramMessageRequest(
            @JsonProperty("message_id") Long messageId,
            @JsonProperty("business_connection_id") String businessConnectionId,
            TelegramChatRequest chat,
            @JsonProperty("from") TelegramUserRequest from,
            String text,
            String caption,
            TelegramDocumentRequest document,
            java.util.List<TelegramPhotoSizeRequest> photo,
            TelegramVoiceRequest voice,
            TelegramContactRequest contact) {
    }

    public record TelegramDocumentRequest(
            @JsonProperty("file_id") String fileId,
            @JsonProperty("file_unique_id") String fileUniqueId,
            @JsonProperty("file_name") String fileName,
            @JsonProperty("mime_type") String mimeType,
            @JsonProperty("file_size") Long fileSize) {
    }

    public record TelegramPhotoSizeRequest(
            @JsonProperty("file_id") String fileId,
            @JsonProperty("file_unique_id") String fileUniqueId,
            Integer width,
            Integer height,
            @JsonProperty("file_size") Long fileSize) {
    }

    public record TelegramVoiceRequest(
            @JsonProperty("file_id") String fileId,
            @JsonProperty("file_unique_id") String fileUniqueId,
            @JsonProperty("mime_type") String mimeType,
            @JsonProperty("file_size") Long fileSize,
            Integer duration) {
    }

    public record TelegramContactRequest(
            @JsonProperty("phone_number") String phoneNumber,
            @JsonProperty("user_id") Long userId,
            @JsonProperty("first_name") String firstName) {
    }

    public record TelegramChatRequest(Long id, String type) {
    }

    public record TelegramUserRequest(
            Long id,
            @JsonProperty("first_name") String firstName,
            @JsonProperty("last_name") String lastName,
            String username) {
    }
}
