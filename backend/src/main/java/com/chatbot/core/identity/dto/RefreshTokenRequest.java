package com.chatbot.core.identity.dto;

import lombok.Builder;
import jakarta.validation.constraints.NotBlank;

@Builder
public record RefreshTokenRequest(
        @NotBlank
        String refreshToken
) {}
