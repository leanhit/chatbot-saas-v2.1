package com.chatbot.core.webchat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateWebWidgetRequest(
        @NotBlank(message = "Widget name is required")
        @Size(max = 200)
        String name,

        String botId,

        @Size(max = 500)
        String allowedDomains,

        @Size(max = 1000)
        String welcomeMessage
) {}
