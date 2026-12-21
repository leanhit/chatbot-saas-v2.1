package com.chatbot.spokes.facebook.token.dto;

import com.chatbot.spokes.facebook.token.service.FacebookTokenManager.TokenStatus;

import java.time.LocalDateTime;

public record FacebookPageTokenHealth(
        String pageId,
        TokenStatus status,
        LocalDateTime expiresAt,
        LocalDateTime tokenUpdatedAt,
        boolean enabled) {
}
