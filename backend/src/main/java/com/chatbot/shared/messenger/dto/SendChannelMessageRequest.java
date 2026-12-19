package com.chatbot.shared.messenger.dto;

import java.util.UUID;

/**
 * Request gửi tin nhắn ra ngoài qua một connection cụ thể.
 * DTO nội bộ dùng chung cho mọi kênh.
 */
public record SendChannelMessageRequest(
        UUID connectionId,
        String externalUserId,
        String content,
        /** Loại tin nhắn, mặc định TEXT */
        String messageType
) {
    public SendChannelMessageRequest(UUID connectionId, String externalUserId, String content) {
        this(connectionId, externalUserId, content, "TEXT");
    }
}
