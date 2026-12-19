package com.chatbot.core.identity.dto;

import lombok.Builder;

@Builder
public record UserResponse(
        String token,
        String refreshToken,
        AuthUserResponse user
) {
    public UserResponse(String token, AuthUserResponse user) {
        this(token, null, user);
    }
}
