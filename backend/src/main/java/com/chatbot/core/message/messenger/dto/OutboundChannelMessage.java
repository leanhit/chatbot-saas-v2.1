package com.chatbot.core.message.messenger.dto;

import java.util.UUID;
import java.util.Map;

/**
 * Outbound message đã normalize, sẵn sàng dispatch qua provider.
 * DTO nội bộ dùng chung cho mọi kênh.
 */
public record OutboundChannelMessage(
        UUID connectionId,
        String externalUserId,
        String content,
        String messageType,
        String idempotencyKey,
        Map<String, Object> metadata
) {
    public OutboundChannelMessage(UUID connectionId, String externalUserId,
                                  String content, String messageType) {
        this(connectionId, externalUserId, content, messageType, null, Map.of());
    }
}
