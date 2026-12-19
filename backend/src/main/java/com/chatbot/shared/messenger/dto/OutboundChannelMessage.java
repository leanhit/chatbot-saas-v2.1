package com.chatbot.shared.messenger.dto;

import java.util.UUID;

/**
 * Outbound message đã normalize, sẵn sàng dispatch qua provider.
 * DTO nội bộ dùng chung cho mọi kênh.
 */
public record OutboundChannelMessage(
        UUID connectionId,
        String externalUserId,
        String content,
        String messageType
) {}
