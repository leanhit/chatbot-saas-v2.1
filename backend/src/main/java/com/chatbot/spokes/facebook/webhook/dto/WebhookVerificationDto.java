package com.chatbot.spokes.facebook.webhook.dto;

import lombok.Builder;

import jakarta.validation.constraints.NotBlank;

public record WebhookVerificationDto(
        @NotBlank(message = "Hub mode is required")
        String mode,
        @NotBlank(message = "Hub verify token is required")
        String verifyToken,
        @NotBlank(message = "Hub challenge is required")
        String challenge
) {public boolean isSubscriptionMode() {
        return "subscribe".equals(mode);
    }
public boolean isPageMode() {
        return "page".equals(mode);
    }
}
