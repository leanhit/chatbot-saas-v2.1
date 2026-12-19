package com.chatbot.spokes.facebook.dto;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Payload for Facebook Connection - used for cross-spoke communication
 * This decouples the internal FacebookConnection entity from other spokes
 */
public record FacebookConnectionPayload(
        UUID id,
        Long tenantId,
        String botId,
        String botName,
        String pageId,
        String ownerId,
        String pageAccessToken,
        boolean isActive,
        boolean isEnabled,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
