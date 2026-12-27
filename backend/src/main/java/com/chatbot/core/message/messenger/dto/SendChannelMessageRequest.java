package com.chatbot.core.message.messenger.dto;

import java.util.UUID;
import java.util.Map;

/**
 * Request gửi tin nhắn ra ngoài qua một connection cụ thể.
 * DTO nội bộ dùng chung cho mọi kênh.
 */
public record SendChannelMessageRequest(
        UUID connectionId,
        String externalUserId,
        String content,
        /** Loại tin nhắn, mặc định TEXT */
        String messageType,
        String idempotencyKey,
        Map<String, Object> metadata
) {
    public SendChannelMessageRequest(UUID connectionId, String externalUserId, String content) {
        this(connectionId, externalUserId, content, "TEXT", null, Map.of());
    }
    public SendChannelMessageRequest(UUID connectionId, String externalUserId,
                                     String content, String messageType) {
        this(connectionId, externalUserId, content, messageType, null, Map.of());
    }
}
