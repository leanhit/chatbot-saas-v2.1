package com.chatbot.core.identity.dto;

import lombok.Builder;

@Builder
public record TokenRefreshResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn
) {
    public TokenRefreshResponse {
        if (tokenType == null) {
            tokenType = "Bearer";
        }
    }
}
