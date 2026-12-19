package com.chatbot.spokes.facebook.dto;

import lombok.Builder;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * DTO for Facebook Message - used for cross-spoke communication
 */
public record FacebookMessageDto(
        String messageId,
        String senderId,
        String recipientId,
        String messageText,
        String messageType,
        Map<String, Object> attachments,
        LocalDateTime timestamp,
        UUID connectionId,
        Long tenantId
) {}
