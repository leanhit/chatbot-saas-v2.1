package com.chatbot.core.payment.gateway.dto;

import com.chatbot.core.payment.gateway.model.Webhook;
import jakarta.validation.constraints.NotBlank;

import java.util.Set;

public record WebhookRequest(
        @NotBlank(message = "name is required")
        String name,
        @NotBlank(message = "url is required")
        String url,
        String secret,
        Boolean isActive,
        Set<Webhook.WebhookEventType> eventTypes,
        Integer retryCount,
        Integer timeoutSeconds,
        String description
) {}
